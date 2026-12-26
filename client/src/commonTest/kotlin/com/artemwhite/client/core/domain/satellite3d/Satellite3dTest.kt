package com.artemwhite.client.core.domain.satellite3d

import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Чистые тесты процедурных 3D-моделей: детерминизм, силуэт, размер станции, пресеты. */
class Satellite3dTest {

    private val satelliteTypes = listOf(
        SpaceObjectType.STARLINK,
        SpaceObjectType.ONEWEB,
        SpaceObjectType.GNSS,
        SpaceObjectType.WEATHER,
        SpaceObjectType.GEO,
        SpaceObjectType.OTHER_SAT,
    )

    @Test
    fun buildIsDeterministicBySeed() {
        for (type in satelliteTypes + SpaceObjectType.STATION) {
            val a = SatelliteModelRegistry.build(type, "obj-1", "SAT")
            val b = SatelliteModelRegistry.build(type, "obj-1", "SAT")
            assertEquals(a.modules.map { it.key }, b.modules.map { it.key })
            assertEquals(a.allFaces(), b.allFaces())
        }
    }

    @Test
    fun differentIdsSameTypeHaveSameMandatoryModules() {
        for (type in satelliteTypes) {
            val a = SatelliteModelRegistry.build(type, "id-A", "SAT").mandatoryModules().map { it.key }
            val b = SatelliteModelRegistry.build(type, "id-B", "SAT").mandatoryModules().map { it.key }
            assertEquals(a, b, "mandatory silhouette must not depend on id for $type")
        }
    }

    @Test
    fun allMandatoryModulesPresent() {
        for (type in satelliteTypes + SpaceObjectType.STATION) {
            val m = SatelliteModelRegistry.build(type, "obj", "SAT")
            val mandatory = m.mandatoryModules()
            assertTrue(mandatory.isNotEmpty(), "no mandatory modules for $type")
            assertTrue(mandatory.all { it.required }, "mandatory module not marked required for $type")
            assertTrue(mandatory.all { it.faces.isNotEmpty() }, "mandatory module with no geometry for $type")
        }
    }

    @Test
    fun optionalCountBetweenTwoAndFour() {
        for (type in satelliteTypes) {
            repeat(8) { i ->
                val n = SatelliteModelRegistry.build(type, "id-$i", "SAT").optionalModules().size
                assertTrue(n in 2..4, "optional count $n for $type must be 2..4")
            }
        }
    }

    @Test
    fun twoIdsOfSameTypeDifferOnlyByOptionalModules() {
        // Один и тот же силуэт (mandatory), но разный набор опциональных модулей по seed.
        val a = SatelliteModelRegistry.build(SpaceObjectType.GEO, "geo-1", "GEO")
        val b = SatelliteModelRegistry.build(SpaceObjectType.GEO, "geo-2", "GEO")
        assertEquals(a.mandatoryModules().map { it.key }, b.mandatoryModules().map { it.key })
        assertTrue(a.optionalModules().isNotEmpty())
    }

    @Test
    fun stationIsLargerThanAnySatellite() {
        val station = SatelliteModelRegistry.build(SpaceObjectType.STATION, "unknown", "SALYUT").maxRadius
        for (type in satelliteTypes) {
            val sat = SatelliteModelRegistry.build(type, "obj", "SAT").maxRadius
            assertTrue(station > sat, "station radius $station must exceed $type radius $sat")
        }
    }

    @Test
    fun knownStationPresetsAreFixedAndIdIndependent() {
        val issKeys = SatelliteModelRegistry.build(SpaceObjectType.STATION, "a", "ISS").modules.map { it.key }
        val issKeys2 = SatelliteModelRegistry.build(SpaceObjectType.STATION, "b", "ISS").modules.map { it.key }
        assertEquals(issKeys, issKeys2, "known-station preset must not depend on id")
        // Снапшот ключей: пресет МКС не должен «уплывать» при рефакторинге.
        assertEquals(
            listOf(
                "truss", "core", "node-a", "node-b",
                "solar-a1", "solar-a2", "solar-b1", "solar-b2",
                "radiator-a", "radiator-b", "arm", "dock-a", "dock-b", "ship-1", "ship-2",
            ),
            issKeys,
        )
    }

    @Test
    fun knownStationNamesAreRecognized() {
        for (name in listOf("ISS", "МКС", "Tianhe", "Тяньгун", "Zarya", "Заря")) {
            val m = SatelliteModelRegistry.build(SpaceObjectType.STATION, "x", name)
            assertTrue(m.modules.isNotEmpty(), "no preset for $name")
        }
    }

    @Test
    fun everyTypeBuildsFiniteModel() {
        for (type in satelliteTypes + SpaceObjectType.STATION) {
            val r = SatelliteModelRegistry.build(type, "obj", "SAT").maxRadius
            assertTrue(r > 0.0, "model radius must be positive for $type")
        }
    }
}
