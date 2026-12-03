package com.artemwhite.satellite.adapter.inbound.scheduler

import com.artemwhite.satellite.application.usecase.SyncSatellitesUseCase
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * Drives the periodic TLE sync. Scheduling is a driving adapter: it simply
 * triggers the use case on a fixed delay and keeps a failure in one run from
 * killing the scheduler.
 */
@Component
class SatelliteSyncScheduler(
    private val syncSatellites: SyncSatellitesUseCase,
) {
    private val log = LoggerFactory.getLogger(SatelliteSyncScheduler::class.java)

    @Scheduled(
        fixedDelayString = "\${satellite.sync.interval-ms:3600000}",
        initialDelayString = "\${satellite.sync.initial-delay-ms:30000}",
    )
    fun syncPeriodically() {
        try {
            syncSatellites.sync()
        } catch (e: RuntimeException) {
            log.error("Scheduled satellite sync failed", e)
        }
    }
}
