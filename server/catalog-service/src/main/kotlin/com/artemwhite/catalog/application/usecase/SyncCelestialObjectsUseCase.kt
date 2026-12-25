package com.artemwhite.catalog.application.usecase

import com.artemwhite.catalog.domain.models.CelestialCandidate
import com.artemwhite.catalog.domain.models.CelestialSyncReport
import com.artemwhite.catalog.domain.models.SpaceObject
import com.artemwhite.catalog.domain.ports.outbound.CelestialObjectSource
import com.artemwhite.catalog.domain.ports.outbound.Clock
import com.artemwhite.catalog.domain.ports.outbound.SpaceObjectRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * Идемпотентный синк небесных объектов из внешних источников (Horizons, NeoWs,
 * Exoplanet Archive, SBDB, CelesTrak). Объект с новой парой (sourceType, sourceId)
 * создаётся с орбитальными элементами, подкатегорией и ссылкой на родителя;
 * существующий — получает апдейт элементов/родителя (upsert). Если источник задал
 * стабильный [CelestialCandidate.id], он используется как UUID объекта (спутники
 * CelesTrak выводят его из NORAD id), иначе синк генерирует случайный id. Сбой одного
 * источника не прерывает остальные — счётчик [CelestialSyncReport.failedSources]
 * фиксирует неудачу без распада.
 */
@Service
class SyncCelestialObjectsUseCase(
    private val sources: List<CelestialObjectSource>,
    private val repository: SpaceObjectRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(SyncCelestialObjectsUseCase::class.java)

    fun sync(): CelestialSyncReport {
        var created = 0
        var updated = 0
        var failedSources = 0

        for (source in sources) {
            try {
                for (candidate in source.fetch()) {
                    val parentId = resolveParent(candidate)
                    val existing = repository.findBySource(candidate.sourceType, candidate.sourceId)
                    if (existing == null) {
                        repository.save(
                            SpaceObject.create(
                                id = candidate.id ?: UUID.randomUUID(),
                                name = candidate.name,
                                category = candidate.category,
                                subcategory = candidate.subcategory,
                                description = candidate.description,
                                sourceId = candidate.sourceId,
                                sourceType = candidate.sourceType,
                                now = clock.now(),
                                orbitalElements = candidate.orbitalElements,
                                parentObjectId = parentId,
                            ),
                        )
                        created++
                    } else {
                        existing.updateOrbitalElements(candidate.orbitalElements, parentId, clock.now())
                        repository.save(existing)
                        updated++
                    }
                }
            } catch (e: RuntimeException) {
                failedSources++
                log.error("Celestial source {} failed: {}", source::class.simpleName, e.message, e)
            }
        }

        log.info("Celestial sync finished: created={}, updated={}, failedSources={}", created, updated, failedSources)
        return CelestialSyncReport(created = created, skipped = updated, failedSources = failedSources)
    }

    /** Резолвит родителя (планету для луны) по паре (parentSourceType, parentSourceId). */
    private fun resolveParent(candidate: CelestialCandidate): UUID? {
        val parentSourceId = candidate.parentSourceId ?: return null
        val parentSourceType = candidate.parentSourceType ?: candidate.sourceType
        return repository.findBySource(parentSourceType, parentSourceId)?.id
    }
}
