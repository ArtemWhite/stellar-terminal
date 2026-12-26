package com.artemwhite.client.core.domain.satellite

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.OrbitalElements as ModelOrbitalElements
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.testutil.sampleSpaceObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Характеризационные тесты визуальной типизации спутников: привязывают текущее
 * поведение [SpaceObject.spaceObjectType] / [visibleSatelliteIds] до миграции,
 * чтобы рефакторинг не изменил отображение.
 */
class SatelliteTypesTest {

    @Test
    fun nonSatelliteCategoryIsOtherSat() {
        assertEquals(
            SpaceObjectType.OTHER_SAT,
            sampleSpaceObject(category = ObjectCategory.STAR).spaceObjectType(),
        )
    }

    @Test
    fun stationSubcategoryMapsToStation() {
        assertEquals(
            SpaceObjectType.STATION,
            sampleSpaceObject(subcategory = SatelliteSubcategory.STATION).spaceObjectType(),
        )
    }

    @Test
    fun navigationAndWeatherSubcategoriesMapToTypes() {
        assertEquals(
            SpaceObjectType.GNSS,
            sampleSpaceObject(subcategory = SatelliteSubcategory.NAVIGATION).spaceObjectType(),
        )
        assertEquals(
            SpaceObjectType.WEATHER,
            sampleSpaceObject(subcategory = SatelliteSubcategory.WEATHER).spaceObjectType(),
        )
    }

    @Test
    fun constellationNamesMapToVisualTypes() {
        assertEquals(
            SpaceObjectType.STARLINK,
            sampleSpaceObject(name = "STARLINK-1234", subcategory = SatelliteSubcategory.COMMUNICATION).spaceObjectType(),
        )
        assertEquals(
            SpaceObjectType.ONEWEB,
            sampleSpaceObject(name = "ONEWEB-0045", subcategory = SatelliteSubcategory.COMMUNICATION).spaceObjectType(),
        )
    }

    @Test
    fun geostationaryPeriodMapsToGeo() {
        val geo = sampleSpaceObject(
            name = "GEOSAT",
            subcategory = null,
            orbitalElements = ModelOrbitalElements(periodDays = 1.0),
        )
        assertEquals(SpaceObjectType.GEO, geo.spaceObjectType())
    }

    @Test
    fun unnamedUncategorisedSatelliteIsOtherSat() {
        val s = sampleSpaceObject(
            name = "METEOR-M",
            subcategory = SatelliteSubcategory.SCIENTIFIC,
            orbitalElements = ModelOrbitalElements(periodDays = 0.1),
        )
        assertEquals(SpaceObjectType.OTHER_SAT, s.spaceObjectType())
    }

    @Test
    fun visibleSatelliteIdsIncludesOnlySatellitesByDefault() {
        val objects = listOf(
            sampleSpaceObject(id = "1", name = "STARLINK-1", subcategory = SatelliteSubcategory.COMMUNICATION),
            sampleSpaceObject(id = "2", name = "GPS-1", subcategory = SatelliteSubcategory.NAVIGATION),
            sampleSpaceObject(id = "3", name = "Проксима", category = ObjectCategory.STAR),
        )
        assertEquals(
            setOf("1", "2"),
            visibleSatelliteIds(objects, DEFAULT_SATELLITE_TYPE_SETTINGS, null),
        )
    }

    @Test
    fun hiddenTypeExcludesItsSatellites() {
        val objects = listOf(
            sampleSpaceObject(id = "1", name = "STARLINK-1", subcategory = SatelliteSubcategory.COMMUNICATION),
            sampleSpaceObject(id = "2", name = "GPS-1", subcategory = SatelliteSubcategory.NAVIGATION),
        )
        val types = DEFAULT_SATELLITE_TYPE_SETTINGS +
            (SpaceObjectType.STARLINK to SatelliteTypeSettings(visible = false))
        assertEquals(
            setOf("2"),
            visibleSatelliteIds(objects, types, null),
        )
    }

    @Test
    fun countLimitsToFirstNByStableIdSort() {
        val objects = (0 until 10).map {
            sampleSpaceObject(id = "s$it", name = "STARLINK-$it", subcategory = SatelliteSubcategory.COMMUNICATION)
        }
        val types = DEFAULT_SATELLITE_TYPE_SETTINGS +
            (SpaceObjectType.STARLINK to SatelliteTypeSettings(count = 3))
        assertEquals(
            setOf("s0", "s1", "s2"),
            visibleSatelliteIds(objects, types, null),
        )
    }

    @Test
    fun zeroCountExcludesType() {
        val objects = listOf(
            sampleSpaceObject(id = "1", name = "STARLINK-1", subcategory = SatelliteSubcategory.COMMUNICATION),
        )
        val types = DEFAULT_SATELLITE_TYPE_SETTINGS +
            (SpaceObjectType.STARLINK to SatelliteTypeSettings(count = 0))
        assertTrue(visibleSatelliteIds(objects, types, null).isEmpty())
    }

    @Test
    fun focusObjectIsAlwaysIncluded() {
        val objects = listOf(
            sampleSpaceObject(id = "hidden", name = "STARLINK-1", subcategory = SatelliteSubcategory.COMMUNICATION),
        )
        val types = DEFAULT_SATELLITE_TYPE_SETTINGS +
            (SpaceObjectType.STARLINK to SatelliteTypeSettings(visible = false))
        assertTrue("hidden" in visibleSatelliteIds(objects, types, focusObjectId = "hidden"))
    }

    @Test
    fun visibleSatelliteIdsIsDeterministic() {
        val objects = (0 until 20).map {
            sampleSpaceObject(id = "s$it", name = "STARLINK-$it", subcategory = SatelliteSubcategory.COMMUNICATION)
        }
        assertEquals(
            visibleSatelliteIds(objects, DEFAULT_SATELLITE_TYPE_SETTINGS, null),
            visibleSatelliteIds(objects, DEFAULT_SATELLITE_TYPE_SETTINGS, null),
        )
    }

    @Test
    fun defaultSettingsCoverEveryTypeWithFullCount() {
        assertEquals(SpaceObjectType.entries.toSet(), DEFAULT_SATELLITE_TYPE_SETTINGS.keys)
        for (s in DEFAULT_SATELLITE_TYPE_SETTINGS.values) {
            assertTrue(s.visible)
            assertEquals(Int.MAX_VALUE, s.count)
            assertEquals(TrajectoryMode.SELECTED_ONLY, s.trajectoryMode)
        }
    }

    @Test
    fun satelliteTypeSettingsDefaults() {
        val s = SatelliteTypeSettings()
        assertTrue(s.visible)
        assertEquals(Int.MAX_VALUE, s.count)
        assertEquals(TrajectoryMode.SELECTED_ONLY, s.trajectoryMode)
        assertEquals(SatelliteTypeSettings.DEFAULT_TAIL_LENGTH, s.tailLength)
        assertEquals(SatelliteTypeSettings.DEFAULT_LINE_OPACITY, s.lineOpacity)
    }
}
