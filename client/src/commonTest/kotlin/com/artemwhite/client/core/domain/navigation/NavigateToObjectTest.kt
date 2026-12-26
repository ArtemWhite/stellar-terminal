package com.artemwhite.client.core.domain.navigation

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.testutil.sampleSpaceObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Характеризационные тесты чистой маршрутизации §8: одна строка таблицы = один тест.
 * Земля определяется по `sourceId == "HORIZONS:399"` (категория PLANET), не по имени.
 */
class NavigateToObjectTest {

    private val earth = sampleSpaceObject(
        id = "earth",
        name = "Земля",
        category = ObjectCategory.PLANET,
        sourceId = EARTH_SOURCE_ID,
    )
    private val satellite = sampleSpaceObject(
        id = "s1",
        name = "STARLINK-1",
        category = ObjectCategory.SATELLITE,
    )
    private val otherPlanet = sampleSpaceObject(
        id = "mars",
        name = "Марс",
        category = ObjectCategory.PLANET,
        sourceId = "HORIZONS:499",
    )

    // --- isEarth: по стабильному id, не по имени ---

    @Test
    fun earthIsDetectedBySourceId() {
        assertTrue(isEarth(earth))
    }

    @Test
    fun planetWithOtherSourceIdIsNotEarth() {
        assertFalse(isEarth(otherPlanet))
    }

    @Test
    fun nonPlanetWithEarthSourceIdIsNotEarth() {
        val notPlanet = sampleSpaceObject(
            category = ObjectCategory.SATELLITE,
            sourceId = EARTH_SOURCE_ID,
        )
        assertFalse(isEarth(notPlanet))
    }

    @Test
    fun earthByNameOnlyIsNotEarth() {
        // Планета с именем «Земля», но другим sourceId, — не Земля по маршрутизации.
        val lookalike = sampleSpaceObject(
            name = "Земля",
            category = ObjectCategory.PLANET,
            sourceId = "OTHER:1",
        )
        assertFalse(isEarth(lookalike))
    }

    // --- Таблица §8: одна строка = один тест ---

    @Test
    fun catalogClickNonEarthOpensObjectDetail() {
        assertEquals(ObjectScreen.OBJECT_DETAIL, navigateToObject(OpenSource.CATALOG, satellite))
    }

    @Test
    fun catalogClickEarthOpensLocalEarth() {
        assertEquals(ObjectScreen.LOCAL_EARTH, navigateToObject(OpenSource.CATALOG, earth))
    }

    @Test
    fun objectPageMoreNonEarthOpensFullscreenViewer() {
        assertEquals(ObjectScreen.FULLSCREEN_VIEWER, navigateToObject(OpenSource.OBJECT_PAGE, satellite))
    }

    @Test
    fun objectPageMoreEarthOpensLocalEarth() {
        assertEquals(ObjectScreen.LOCAL_EARTH, navigateToObject(OpenSource.OBJECT_PAGE, earth))
    }

    @Test
    fun favoritesNonEarthSameAsCatalog() {
        assertEquals(ObjectScreen.OBJECT_DETAIL, navigateToObject(OpenSource.FAVORITES, satellite))
    }

    @Test
    fun favoritesEarthSameAsCatalog() {
        assertEquals(ObjectScreen.LOCAL_EARTH, navigateToObject(OpenSource.FAVORITES, earth))
    }

    @Test
    fun searchNonEarthSameAsCatalog() {
        assertEquals(ObjectScreen.OBJECT_DETAIL, navigateToObject(OpenSource.SEARCH, satellite))
    }

    @Test
    fun searchEarthSameAsCatalog() {
        assertEquals(ObjectScreen.LOCAL_EARTH, navigateToObject(OpenSource.SEARCH, earth))
    }

    @Test
    fun mapClickOnObjectStaysOnMapCard() {
        assertEquals(ObjectScreen.MAP_CARD, navigateToObject(OpenSource.MAP, satellite))
    }

    @Test
    fun mapClickOnEarthOpensLocalEarth() {
        assertEquals(ObjectScreen.LOCAL_EARTH, navigateToObject(OpenSource.MAP, earth))
    }

    @Test
    fun openOnMapOpensGlobalMapFocusedOnObject() {
        assertEquals(ObjectScreen.GLOBAL_MAP, navigateToObject(OpenSource.OPEN_ON_MAP, satellite))
        assertEquals(ObjectScreen.GLOBAL_MAP, navigateToObject(OpenSource.OPEN_ON_MAP, earth))
    }

    // --- canOpenOnMap ---

    @Test
    fun deepFieldObjectsCannotOpenOnMap() {
        assertFalse(canOpenOnMap(sampleSpaceObject(category = ObjectCategory.NEBULA)))
        assertFalse(canOpenOnMap(sampleSpaceObject(category = ObjectCategory.GALAXY)))
        assertFalse(canOpenOnMap(sampleSpaceObject(category = ObjectCategory.EXOPLANET)))
    }

    @Test
    fun solarSystemObjectsCanOpenOnMap() {
        assertTrue(canOpenOnMap(satellite))
        assertTrue(canOpenOnMap(earth))
        assertTrue(canOpenOnMap(sampleSpaceObject(category = ObjectCategory.ASTEROID)))
        assertTrue(canOpenOnMap(sampleSpaceObject(category = ObjectCategory.STAR)))
    }
}
