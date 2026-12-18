package com.artemwhite.catalog.adapter.inbound.scheduler

import com.artemwhite.catalog.application.usecase.SyncCelestialObjectsUseCase
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * Драйвер периодического синка небесных объектов. Планировщик — это driving-адаптер:
 * он лишь запускает use case по fixed-delay и не даёт сбою одного прохода убить планировщик.
 */
@Component
class CelestialSyncScheduler(
    private val syncCelestialObjects: SyncCelestialObjectsUseCase,
) {
    private val log = LoggerFactory.getLogger(CelestialSyncScheduler::class.java)

    @Scheduled(
        fixedDelayString = "\${nasa.sync.interval-ms:86400000}",
        initialDelayString = "\${nasa.sync.initial-delay-ms:60000}",
    )
    fun syncPeriodically() {
        try {
            syncCelestialObjects.sync()
        } catch (e: RuntimeException) {
            log.error("Scheduled celestial sync failed", e)
        }
    }
}
