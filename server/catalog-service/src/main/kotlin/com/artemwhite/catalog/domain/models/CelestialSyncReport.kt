package com.artemwhite.catalog.domain.models

/** Итог одного прохода синхронизации небесных объектов из внешних источников. */
data class CelestialSyncReport(
    val created: Int,
    val skipped: Int,
    val failedSources: Int,
)
