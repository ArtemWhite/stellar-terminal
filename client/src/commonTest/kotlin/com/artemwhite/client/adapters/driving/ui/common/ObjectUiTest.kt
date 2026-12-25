package com.artemwhite.client.adapters.driving.ui.common

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import kotlin.test.Test
import kotlin.test.assertEquals

class ObjectUiTest {

    @Test
    fun stationSubcategoryLabelsAsStation() {
        assertEquals("Станция", SatelliteSubcategory.STATION.label())
    }

    @Test
    fun satelliteSubcategoriesHaveRussianLabels() {
        assertEquals("Навигация", SatelliteSubcategory.NAVIGATION.label())
        assertEquals("Связь", SatelliteSubcategory.COMMUNICATION.label())
        assertEquals("Научный", SatelliteSubcategory.SCIENTIFIC.label())
        assertEquals("Военный", SatelliteSubcategory.MILITARY.label())
        assertEquals("Метеорология", SatelliteSubcategory.WEATHER.label())
        assertEquals("ДЗЗ", SatelliteSubcategory.EARTH_OBSERVATION.label())
    }

    @Test
    fun satelliteStationUsesSubcategoryLabel() {
        assertEquals(
            "Станция",
            ObjectCategory.SATELLITE.displayLabel(SatelliteSubcategory.STATION),
        )
    }

    @Test
    fun satelliteWithoutSubcategoryFallsBackToSatellite() {
        assertEquals("Спутник", ObjectCategory.SATELLITE.displayLabel(null))
    }

    @Test
    fun nonSatellitesIgnoreSubcategory() {
        assertEquals("Планета", ObjectCategory.PLANET.displayLabel(null))
        assertEquals("Звезда", ObjectCategory.STAR.displayLabel(null))
        assertEquals("Галактика", ObjectCategory.GALAXY.displayLabel(null))
    }

    @Test
    fun importedCategoriesHaveRussianLabels() {
        assertEquals("Спутник планеты", ObjectCategory.MOON.label())
        assertEquals("Астероид", ObjectCategory.ASTEROID.label())
        assertEquals("Комета", ObjectCategory.COMET.label())
        assertEquals("Экзопланета", ObjectCategory.EXOPLANET.label())
    }
}
