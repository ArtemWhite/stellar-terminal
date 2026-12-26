package com.artemwhite.client.core.domain.spacemap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Характеризационные тесты чистой математики батч-рендера спутникового роя и каркаса
 * Земли: квантование яркости, затенение телом Земли и конвертация (lon,lat)→сфера.
 */
class SatelliteRenderMathTest {

    // --- satelliteBrightnessBucket ---

    @Test
    fun brightnessBucketQuantizesIntoThreeLevels() {
        assertEquals(0, satelliteBrightnessBucket(0.0))
        assertEquals(0, satelliteBrightnessBucket(0.1))
        assertEquals(1, satelliteBrightnessBucket(0.5))
        assertEquals(2, satelliteBrightnessBucket(0.9))
        assertEquals(2, satelliteBrightnessBucket(1.0))
    }

    @Test
    fun brightnessBucketClampsOutOfRange() {
        assertEquals(0, satelliteBrightnessBucket(-1.0))
        assertEquals(2, satelliteBrightnessBucket(1.5))
    }

    // --- satelliteOcclusion ---

    @Test
    fun occlusionFrontWhenNotBehindEarth() {
        assertEquals(
            SatelliteOcclusion.FRONT,
            satelliteOcclusion(depth = 0.0, earthDepth = 0.5, screenDist = 0.0, earthScreenR = 0.1),
        )
        assertEquals(
            SatelliteOcclusion.FRONT,
            satelliteOcclusion(depth = 0.5, earthDepth = 0.5, screenDist = 0.0, earthScreenR = 0.1),
        )
    }

    @Test
    fun occlusionHiddenWhenBehindAndInsideDisc() {
        assertEquals(
            SatelliteOcclusion.OCCLUDED,
            satelliteOcclusion(depth = 1.0, earthDepth = 0.5, screenDist = 0.05, earthScreenR = 0.1),
        )
    }

    @Test
    fun occlusionLimbWhenBehindAndNearOrBeyondEdge() {
        assertEquals(
            SatelliteOcclusion.LIMB,
            satelliteOcclusion(depth = 1.0, earthDepth = 0.5, screenDist = 0.1, earthScreenR = 0.1),
        )
        assertEquals(
            SatelliteOcclusion.LIMB,
            satelliteOcclusion(depth = 1.0, earthDepth = 0.5, screenDist = 0.2, earthScreenR = 0.1),
        )
    }

    @Test
    fun occlusionFrontWhenEarthRadiusIsZero() {
        assertEquals(
            SatelliteOcclusion.FRONT,
            satelliteOcclusion(depth = 1.0, earthDepth = 0.0, screenDist = 0.0, earthScreenR = 0.0),
        )
    }

    // --- satelliteDimFactor ---

    @Test
    fun dimFactorIsOneInFront() {
        assertEquals(1.0, satelliteDimFactor(depth = 0.0, earthDepth = 0.5, screenDist = 0.0, earthScreenR = 0.1), 1e-9)
    }

    @Test
    fun dimFactorMonotonicInScreenDistWhenBehind() {
        val a = satelliteDimFactor(depth = 1.0, earthDepth = 0.5, screenDist = 0.05, earthScreenR = 0.1)
        val b = satelliteDimFactor(depth = 1.0, earthDepth = 0.5, screenDist = 0.10, earthScreenR = 0.1)
        val c = satelliteDimFactor(depth = 1.0, earthDepth = 0.5, screenDist = 0.15, earthScreenR = 0.1)
        assertTrue(a < b)
        assertTrue(b < c)
        assertEquals(SATELLITE_OCCLUDED_DIM, a, 1e-9) // edge 0.5 → t=0 → полностью заслонена
        assertTrue(c <= SATELLITE_LIMB_DIM + 1e-9)
    }

    // --- lonLatToSphere ---

    @Test
    fun lonLatToSphereNorthPole() {
        val p = lonLatToSphere(0.0, 90.0)
        assertEquals(0.0, p.x, 1e-9)
        assertEquals(0.0, p.y, 1e-9)
        assertEquals(1.0, p.z, 1e-9)
    }

    @Test
    fun lonLatToSphereSouthPole() {
        val p = lonLatToSphere(45.0, -90.0)
        assertEquals(0.0, p.x, 1e-9)
        assertEquals(0.0, p.y, 1e-9)
        assertEquals(-1.0, p.z, 1e-9)
    }

    @Test
    fun lonLatToSpherePrimeMeridianEquator() {
        val p = lonLatToSphere(0.0, 0.0)
        assertEquals(1.0, p.x, 1e-9)
        assertEquals(0.0, p.y, 1e-9)
        assertEquals(0.0, p.z, 1e-9)
    }

    @Test
    fun lonLatToSphereNinetyEast() {
        val p = lonLatToSphere(90.0, 0.0)
        assertEquals(0.0, p.x, 1e-9)
        assertEquals(1.0, p.y, 1e-9)
        assertEquals(0.0, p.z, 1e-9)
    }

    // --- satelliteSwarmDimFactor ---

    @Test
    fun swarmDimFactorIsOneBelowAndAtStartThreshold() {
        assertEquals(1f, satelliteSwarmDimFactor(0))
        assertEquals(1f, satelliteSwarmDimFactor(SWARM_DIM_START))
    }

    @Test
    fun swarmDimFactorDimsAboveStartAndNeverBelowFloor() {
        val justAbove = satelliteSwarmDimFactor(SWARM_DIM_START + 1)
        val huge = satelliteSwarmDimFactor(10_000)
        assertTrue(justAbove < 1f)
        assertTrue(huge < justAbove)
        assertTrue(huge >= SWARM_DIM_FLOOR)
    }
}
