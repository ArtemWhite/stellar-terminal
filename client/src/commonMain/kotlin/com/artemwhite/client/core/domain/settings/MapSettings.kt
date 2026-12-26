package com.artemwhite.client.core.domain.settings

import com.artemwhite.client.core.domain.catalog.CatalogSortField
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.satellite.DEFAULT_SATELLITE_TYPE_SETTINGS
import com.artemwhite.client.core.domain.satellite.SatelliteTypeSettings
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.spacemap.MarkerKind
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE

/**
 * Настройки отображения карты: типы тел для траекторий, их число, плотность
 * «многочисленных» тел, фильтры каталога, его клиентская сортировка и независимые
 * настройки типов спутников. Чистый домен без привязки к проводному формату
 * (сериализуемый снимок — `com.artemwhite.client.core.application.settings.DisplaySettingsPayload`).
 */
data class MapSettings(
    val trajectoryTypes: Set<MarkerKind> = DEFAULT_TRAJECTORY_TYPES,
    val trajectoryCount: Int = DEFAULT_TRAJECTORY_COUNT,
    val objectPercents: Map<MarkerKind, Int> = DEFAULT_OBJECT_PERCENTS,
    val filterCategories: Set<ObjectCategory> = emptySet(),
    val filterStatus: ObjectStatus? = null,
    val satelliteTypes: Map<SpaceObjectType, SatelliteTypeSettings> = DEFAULT_SATELLITE_TYPE_SETTINGS,
    val orbitShellBase: Double = ORBIT_SHELL_BASE,
    val backgroundEffects: BackgroundEffects = BackgroundEffects.FULL,
    val catalogSortField: CatalogSortField = CatalogSortField.NAME,
    val catalogSortAscending: Boolean = true,
) {
    companion object {
        val DEFAULT_TRAJECTORY_TYPES: Set<MarkerKind> =
            setOf(MarkerKind.PLANET, MarkerKind.ASTEROID, MarkerKind.COMET)

        const val DEFAULT_TRAJECTORY_COUNT: Int = 60

        val DEFAULT_OBJECT_PERCENTS: Map<MarkerKind, Int> =
            mapOf(
                MarkerKind.ASTEROID to 100,
                MarkerKind.COMET to 100,
                MarkerKind.MOON to 100,
                MarkerKind.SATELLITE to 100,
            )
    }
}
