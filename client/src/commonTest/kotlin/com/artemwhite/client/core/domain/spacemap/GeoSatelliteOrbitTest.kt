package com.artemwhite.client.core.domain.spacemap

import com.artemwhite.client.core.domain.model.OrbitalElements as ModelOrbitalElements
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite.spaceObjectType
import com.artemwhite.client.testutil.sampleSpaceObject
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Тесты GEO-орбит без «бублика» (Block 3): GEO без реального наклонения больше не лежит
 * на экваторе (базовое наклонение 45°), а SIM-ветка использует GEO-потолок радиуса.
 */
class GeoSatelliteOrbitTest {

    @Test
    fun geoOrbitSpecIsDeterministic() {
        val geo = sampleSpaceObject(
            id = "geo-1",
            name = "GEO 1",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 1.0),
        )
        assertEquals(satelliteOrbitSpecFor(geo), satelliteOrbitSpecFor(geo))
    }

    @Test
    fun geoOrbitWithoutInclinationLeavesEquatorialPlane() {
        val geo = sampleSpaceObject(
            id = "geo-1",
            name = "GEO 1",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 1.0),
        )
        val spec = satelliteOrbitSpecFor(geo)
        assertFalse(spec.simulated)
        assertTrue(spec.inclinationDeg > 20.0) // база 45 ± 10, а не экватор (0)
        val path = satelliteOrbitPath3(spec, Vec3(0.0, 0.0, 0.0), segments = 48)
        assertTrue(path.any { abs(it.z) > 0.0 }) // плоскость покидает экватор
    }

    @Test
    fun geoSimulatedRadiusBoundsUseGeoShell() {
        // SIM-ветка спутников БЕЗ орбитальных элементов не может быть GEO: тип GEO
        // выводится только из периода 0.9..1.1, который приходит вместе с элементами.
        // Ветка `kMax = ORBIT_SHELL_K_GEO` в satelliteOrbitSpecFor поэтому защитная —
        // проверяем константы и что радиус SIM-спутника гарантированно не выходит за GEO-потолок.
        assertTrue(ORBIT_SHELL_K_GEO > ORBIT_SHELL_K_MAX)
        val sim = sampleSpaceObject(id = "geo-1", name = "GEO 1")
        assertTrue(sim.spaceObjectType() != SpaceObjectType.GEO)
        val spec = satelliteOrbitSpecFor(sim)
        val geoHigh = EARTH_RADIUS * ORBIT_SHELL_BASE * ORBIT_SHELL_K_GEO
        assertTrue(spec.radius <= geoHigh)
    }
}
