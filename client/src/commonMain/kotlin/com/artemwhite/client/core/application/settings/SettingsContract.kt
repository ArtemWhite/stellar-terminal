package com.artemwhite.client.core.application.settings

import com.artemwhite.client.core.domain.catalog.CatalogSortField
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.satellite.DEFAULT_SATELLITE_TYPE_SETTINGS
import com.artemwhite.client.core.domain.satellite.SatelliteTypeSettings
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.settings.BackgroundEffects
import com.artemwhite.client.core.domain.settings.MapSettings
import com.artemwhite.client.core.domain.spacemap.MarkerKind
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE_MAX
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE_MIN
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Сериализуемый снимок настроек — совпадает по именам полей с backend
 * `SettingsRequest` / `SettingsResponse` (enum-значения передаются по `name`).
 * `satelliteTypes` — дополнительное поле, которого нет на сервере (игнорируется), поэтому
 * при чтении ответа сервера оно отсутствует и заполняется значениями по умолчанию.
 */
@Serializable
data class DisplaySettingsPayload(
    val trajectoryTypes: List<String> = emptyList(),
    val trajectoryCount: Int = MapSettings.DEFAULT_TRAJECTORY_COUNT,
    val objectPercents: Map<String, Int> = emptyMap(),
    val filterCategories: List<String> = emptyList(),
    val filterStatus: String? = null,
    val satelliteTypes: Map<String, SatelliteTypeSettings> = emptyMap(),
    val orbitShellBase: Double = ORBIT_SHELL_BASE,
    val backgroundEffects: String = BackgroundEffects.FULL.name,
    val catalogSortField: String = CatalogSortField.NAME.name,
    val catalogSortAscending: Boolean = true,
)

fun MapSettings.toPayload(): DisplaySettingsPayload = DisplaySettingsPayload(
    trajectoryTypes = trajectoryTypes.map { it.name },
    trajectoryCount = trajectoryCount,
    objectPercents = objectPercents.mapKeys { it.key.name },
    filterCategories = filterCategories.map { it.name },
    filterStatus = filterStatus?.name,
    satelliteTypes = satelliteTypes.mapKeys { it.key.name },
    orbitShellBase = orbitShellBase,
    backgroundEffects = backgroundEffects.name,
    catalogSortField = catalogSortField.name,
    catalogSortAscending = catalogSortAscending,
)

fun DisplaySettingsPayload.toSettings(): MapSettings = MapSettings(
    // Пустой список — легитимный выбор пользователя (все типы выключены), не сбрасываем.
    trajectoryTypes = trajectoryTypes
        .mapNotNull { name -> MarkerKind.entries.firstOrNull { it.name == name } }
        .toSet(),
    trajectoryCount = trajectoryCount.coerceAtLeast(0),
    objectPercents = objectPercents
        .mapNotNull { (name, pct) ->
            MarkerKind.entries.firstOrNull { it.name == name }?.let { it to pct.coerceIn(0, 100) }
        }
        .toMap()
        .ifEmpty { MapSettings.DEFAULT_OBJECT_PERCENTS },
    filterCategories = filterCategories
        .mapNotNull { name -> ObjectCategory.entries.firstOrNull { it.name == name } }
        .toSet(),
    filterStatus = filterStatus?.let { name -> ObjectStatus.entries.firstOrNull { it.name == name } },
    satelliteTypes = satelliteTypes
        .mapNotNull { (name, s) ->
            SpaceObjectType.entries.firstOrNull { it.name == name }?.let { it to s }
        }
        .toMap()
        .ifEmpty { DEFAULT_SATELLITE_TYPE_SETTINGS },
    orbitShellBase = orbitShellBase.coerceIn(ORBIT_SHELL_BASE_MIN, ORBIT_SHELL_BASE_MAX),
    backgroundEffects = BackgroundEffects.entries.firstOrNull { it.name == backgroundEffects }
        ?: BackgroundEffects.FULL,
    catalogSortField = CatalogSortField.entries.firstOrNull { it.name == catalogSortField }
        ?: CatalogSortField.NAME,
    catalogSortAscending = catalogSortAscending,
)

private val settingsJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    encodeDefaults = true
}

internal fun MapSettings.encode(): String = settingsJson.encodeToString(toPayload())

internal fun decodeSettings(raw: String?): MapSettings? =
    raw?.let { runCatching { settingsJson.decodeFromString<DisplaySettingsPayload>(it).toSettings() }.getOrNull() }
