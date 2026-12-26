package com.artemwhite.client.core.domain.viewer

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Чистые тесты value-noise (§9.2): детерминизм, ограниченность диапазона, отличие seed. */
class ValueNoiseTest {

    private val probePoints = listOf(
        0.0 to 0.0,
        1.5 to -2.25,
        -7.0 to 3.3,
        123.456 to -0.001,
        42.0 to 42.0,
    )

    @Test
    fun sameSeedProducesSameValues() {
        val a = ValueNoise("galaxy-noise")
        val b = ValueNoise("galaxy-noise")
        for ((x, y) in probePoints) {
            assertEquals(a.noise1D(x), b.noise1D(x), "noise1D($x) must be stable")
            assertEquals(a.noise2D(x, y), b.noise2D(x, y), "noise2D($x,$y) must be stable")
            assertEquals(a.fbm1D(x), b.fbm1D(x), "fbm1D($x) must be stable")
            assertEquals(a.fbm2D(x, y), b.fbm2D(x, y), "fbm2D($x,$y) must be stable")
        }
    }

    @Test
    fun differentSeedsProduceDifferentValues() {
        val a = ValueNoise("seed-a")
        val b = ValueNoise("seed-b")
        var differs = false
        for ((x, y) in probePoints) {
            if (a.noise2D(x, y) != b.noise2D(x, y)) differs = true
        }
        assertTrue(differs, "two seeds must diverge on at least one probe point")
    }

    @Test
    fun noise1DIsBoundedToUnitRange() {
        val n = ValueNoise("bounded-1d")
        for (x in -50..50 step 3) {
            val v = n.noise1D(x.toDouble() * 0.7)
            assertTrue(v in -1.0..1.0, "noise1D($x)=$v out of range")
        }
    }

    @Test
    fun noise2DIsBoundedToUnitRange() {
        val n = ValueNoise("bounded-2d")
        for (x in -30..30 step 5) {
            for (y in -30..30 step 5) {
                val v = n.noise2D(x.toDouble() * 0.9, y.toDouble() * 0.9)
                assertTrue(v in -1.0..1.0, "noise2D($x,$y)=$v out of range")
            }
        }
    }

    @Test
    fun fbm1DIsBoundedToUnitRange() {
        val n = ValueNoise("bounded-fbm1d")
        for (x in -50..50 step 3) {
            val v = n.fbm1D(x.toDouble() * 0.6, octaves = 4)
            assertTrue(v in -1.0..1.0, "fbm1D($x)=$v out of range")
        }
    }

    @Test
    fun fbm2DIsBoundedToUnitRange() {
        val n = ValueNoise("bounded-fbm2d")
        for (x in -20..20 step 4) {
            for (y in -20..20 step 4) {
                val v = n.fbm2D(x.toDouble() * 0.8, y.toDouble() * 0.8, octaves = 3)
                assertTrue(v in -1.0..1.0, "fbm2D($x,$y)=$v out of range")
            }
        }
    }

    @Test
    fun latticeIsDeterministicAcrossInstances() {
        // Разные экземпляры одного seed, вызванные в разном порядке, дают одинаковую решётку.
        val a = ValueNoise("lattice")
        val b = ValueNoise("lattice")
        // «Сбить» порядок вызовов.
        a.noise2D(1.0, 1.0)
        b.fbm2D(2.0, 3.0)
        assertEquals(a.noise2D(0.25, 0.75), b.noise2D(0.25, 0.75))
        assertEquals(a.noise1D(-1.5), b.noise1D(-1.5))
    }

    @Test
    fun fbm2DHasFiniteOutput() {
        val n = ValueNoise("finite")
        val v = n.fbm2D(1e9, -1e9, octaves = 5)
        assertTrue(v.isFinite(), "fbm2D must be finite for large coordinates")
        assertTrue(abs(v) <= 1.0, "fbm2D must stay in [-1,1], got $v")
    }
}
