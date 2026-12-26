package com.artemwhite.client.core.domain.settings

import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.catalog.CatalogSortField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import com.artemwhite.client.core.domain.satellite.DEFAULT_SATELLITE_TYPE_SETTINGS
import com.artemwhite.client.core.domain.settings.BackgroundEffects
import com.artemwhite.client.core.domain.spacemap.MarkerKind
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE_MAX
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE_MIN
import com.artemwhite.client.core.application.settings.DisplaySettingsPayload
import com.artemwhite.client.core.application.settings.decodeSettings
import com.artemwhite.client.core.application.settings.encode
import com.artemwhite.client.core.application.settings.toPayload
import com.artemwhite.client.core.application.settings.toSettings

/**
 * Характеризационные тесты настроек отображения и их (де)сериализации: формат
 * сохранённых настроек не должен измениться при миграции, а пустые коллекции —
 * легитимный выбор пользователя, не сбрасываются к дефолту.
 */
class MapSettingsTest {

    @Test
    fun defaultSettingsRoundTripThroughPayload() {
        assertEquals(MapSettings(), MapSettings().toPayload().toSettings())
    }

    @Test
    fun encodeThenDecodeRoundTrips() {
        val s = MapSettings()
        assertEquals(s, decodeSettings(s.encode()))
    }

    @Test
    fun emptyTrajectoryTypesArePreservedNotReset() {
        val s = MapSettings(trajectoryTypes = emptySet())
        assertEquals(emptySet(), s.toPayload().toSettings().trajectoryTypes)
    }

    @Test
    fun unknownEnumNamesAreDropped() {
        val payload = DisplaySettingsPayload(trajectoryTypes = listOf("PLANET", "BOGUS"))
        assertEquals(setOf(MarkerKind.PLANET), payload.toSettings().trajectoryTypes)
    }

    @Test
    fun emptyObjectPercentsFallBackToDefaults() {
        val s = MapSettings(objectPercents = emptyMap())
        assertEquals(MapSettings.DEFAULT_OBJECT_PERCENTS, s.toPayload().toSettings().objectPercents)
    }

    @Test
    fun emptySatelliteTypesFallBackToDefaults() {
        val payload = DisplaySettingsPayload(satelliteTypes = emptyMap())
        assertEquals(DEFAULT_SATELLITE_TYPE_SETTINGS, payload.toSettings().satelliteTypes)
    }

    @Test
    fun filterStatusRoundTrips() {
        assertEquals(
            ObjectStatus.DECAYED,
            MapSettings(filterStatus = ObjectStatus.DECAYED).toPayload().toSettings().filterStatus,
        )
        assertNull(MapSettings().toPayload().toSettings().filterStatus)
    }

    @Test
    fun orbitShellBaseRoundTripsThroughPayload() {
        assertEquals(2.0, MapSettings(orbitShellBase = 2.0).toPayload().toSettings().orbitShellBase)
    }

    @Test
    fun orbitShellBaseClampsToValidRange() {
        // Валидный диапазон настройки — [1.0, 3.0]; значения за его пределами клампятся.
        assertEquals(ORBIT_SHELL_BASE_MIN, DisplaySettingsPayload(orbitShellBase = 0.1).toSettings().orbitShellBase)
        assertEquals(ORBIT_SHELL_BASE_MAX, DisplaySettingsPayload(orbitShellBase = 9.0).toSettings().orbitShellBase)
    }

    @Test
    fun backgroundEffectsRoundTripsThroughPayload() {
        assertEquals(BackgroundEffects.FULL, MapSettings(backgroundEffects = BackgroundEffects.FULL).toPayload().toSettings().backgroundEffects)
        assertEquals(BackgroundEffects.LOW, MapSettings(backgroundEffects = BackgroundEffects.LOW).toPayload().toSettings().backgroundEffects)
        assertEquals(BackgroundEffects.OFF, MapSettings(backgroundEffects = BackgroundEffects.OFF).toPayload().toSettings().backgroundEffects)
    }

    @Test
    fun backgroundEffectsUnknownNameFallsBackToFull() {
        assertEquals(BackgroundEffects.FULL, DisplaySettingsPayload(backgroundEffects = "BOGUS").toSettings().backgroundEffects)
    }

    @Test
    fun backgroundEffectsDefaultsToFullWhenAbsentFromSavedJson() {
        // Старый снимок без поля backgroundEffects должен декодироваться с дефолтом FULL.
        val legacy = """{"trajectoryTypes":["PLANET"],"trajectoryCount":60}"""
        assertEquals(BackgroundEffects.FULL, decodeSettings(legacy)?.backgroundEffects)
    }

    @Test
    fun decodeGarbageReturnsNull() {
        assertNull(decodeSettings("not json"))
        assertNull(decodeSettings(null))
    }

    @Test
    fun catalogSortFieldRoundTripsThroughPayload() {
        for (f in CatalogSortField.entries) {
            assertEquals(f, MapSettings(catalogSortField = f).toPayload().toSettings().catalogSortField)
        }
    }

    @Test
    fun catalogSortAscendingRoundTripsThroughPayload() {
        assertEquals(false, MapSettings(catalogSortAscending = false).toPayload().toSettings().catalogSortAscending)
        assertEquals(true, MapSettings(catalogSortAscending = true).toPayload().toSettings().catalogSortAscending)
    }

    @Test
    fun catalogSortFieldUnknownNameFallsBackToName() {
        assertEquals(
            CatalogSortField.NAME,
            DisplaySettingsPayload(catalogSortField = "BOGUS").toSettings().catalogSortField,
        )
    }

    @Test
    fun catalogSortDefaultsWhenAbsentFromSavedJson() {
        // Старый снимок без полей сортировки декодируется с дефолтами NAME + ascending.
        val legacy = """{"trajectoryTypes":["PLANET"],"trajectoryCount":60}"""
        assertEquals(CatalogSortField.NAME, decodeSettings(legacy)?.catalogSortField)
        assertEquals(true, decodeSettings(legacy)?.catalogSortAscending)
    }
}
