package com.artemwhite.satellite.application.usecase

import com.artemwhite.satellite.domain.models.ActiveTle
import com.artemwhite.satellite.domain.models.OrbitSnapshot
import com.artemwhite.satellite.domain.models.Satellite
import com.artemwhite.satellite.domain.models.SyncReport
import com.artemwhite.satellite.domain.ports.outbound.Clock
import com.artemwhite.satellite.domain.ports.outbound.EventPublisher
import com.artemwhite.satellite.domain.ports.outbound.ObjectRegistryClient
import com.artemwhite.satellite.domain.ports.outbound.PositionCalculator
import com.artemwhite.satellite.domain.ports.outbound.SatelliteRepository
import com.artemwhite.satellite.domain.ports.outbound.TleProvider
import com.artemwhite.shared.model.NoradIds
import com.artemwhite.shared.model.SatelliteEvent
import com.artemwhite.shared.model.enums.EventType
import com.artemwhite.shared.model.enums.ObjectStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class SyncSatellitesUseCase(
    private val repository: SatelliteRepository,
    private val tleProvider: TleProvider,
    private val calculator: PositionCalculator,
    private val registry: ObjectRegistryClient,
    private val eventPublisher: EventPublisher,
    private val clock: Clock,
    @Value("\${satellite.sync.parallelism:8}") private val parallelism: Int,
) {
    private val log = LoggerFactory.getLogger(SyncSatellitesUseCase::class.java)

    fun sync(): SyncReport {
        val now = clock.now()
        val activeByNoradId =
            try {
                tleProvider.fetchActiveSatellites().associateBy { it.noradId }
            } catch (e: RuntimeException) {
                log.error("TLE source is unavailable, aborting sync without decaying anything", e)
                return SyncReport(updated = 0, failed = 0, decayed = 0)
            }

        registerNewSatellites(activeByNoradId)

        val outcomes =
            runBlocking {
                val semaphore = Semaphore(parallelism.coerceAtLeast(1))
                repository.findAll()
                    .map { satellite ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit { process(satellite, activeByNoradId, now) }
                        }
                    }.awaitAll()
            }

        val updated = outcomes.count { it == Outcome.UPDATED }
        val decayed = outcomes.count { it == Outcome.DECAYED }
        val failed = outcomes.count { it == Outcome.FAILED }
        log.info("Sync finished: {} updated, {} decayed, {} failed", updated, decayed, failed)
        return SyncReport(updated = updated, failed = failed, decayed = decayed)
    }

    /**
     * Регистрирует спутники, впервые встреченные в TLE-наборе, но ещё не занесённые
     * в таблицу `satellites`. objectId выводится детерминированно из NORAD id — тот же
     * UUID, который catalog-service использует для SpaceObject, поэтому идентификаторы
     * каталога и спутника совпадают без gRPC-резолва по sourceId.
     */
    private fun registerNewSatellites(activeByNoradId: Map<Int, ActiveTle>) {
        val registeredNoradIds = repository.findAll().map { it.noradId }.toSet()
        activeByNoradId.values
            .filter { it.noradId !in registeredNoradIds }
            .forEach { active ->
                try {
                    repository.saveSatellite(
                        Satellite.create(NoradIds.toObjectId(active.noradId), active.noradId),
                    )
                    log.info("Auto-registered satellite with NORAD id {}", active.noradId)
                } catch (e: RuntimeException) {
                    log.error("Failed to auto-register satellite with NORAD id {}", active.noradId, e)
                }
            }
    }

    private fun process(
        satellite: Satellite,
        activeByNoradId: Map<Int, ActiveTle>,
        now: Instant,
    ): Outcome {
        val activeTle = activeByNoradId[satellite.noradId]
        return if (activeTle == null) {
            decayIfActive(satellite, now)
        } else {
            propagate(satellite, activeTle, now)
        }
    }

    private fun decayIfActive(
        satellite: Satellite,
        now: Instant,
    ): Outcome {
        if (satellite.status != ObjectStatus.ACTIVE) return Outcome.SKIPPED
        return try {
            satellite.changeStatus(ObjectStatus.DECAYED)
            repository.saveSatellite(satellite)
            registry.updateStatus(satellite.objectId, ObjectStatus.DECAYED)
            eventPublisher.publish(
                SatelliteEvent(satellite.objectId, ObjectStatus.DECAYED, EventType.DECAYED, now),
            )
            Outcome.DECAYED
        } catch (e: RuntimeException) {
            log.error("Failed to decay satellite {}", satellite.objectId, e)
            Outcome.FAILED
        }
    }

    private fun propagate(
        satellite: Satellite,
        activeTle: ActiveTle,
        now: Instant,
    ): Outcome =
        try {
            val position = calculator.propagate(activeTle.tle, now)
            repository.saveTle(satellite.objectId, activeTle.tle)
            repository.saveSnapshot(satellite.objectId, OrbitSnapshot(position, now))
            Outcome.UPDATED
        } catch (e: RuntimeException) {
            log.error("Failed to propagate satellite {}", satellite.objectId, e)
            Outcome.FAILED
        }

    private enum class Outcome {
        UPDATED,
        FAILED,
        DECAYED,
        SKIPPED,
    }
}
