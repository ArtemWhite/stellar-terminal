package com.artemwhite.client.core.domain.viewer

import com.artemwhite.client.core.domain.satellite3d.DeterministicRng
import com.artemwhite.client.core.domain.satellite3d.P3
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Чистые тесты геометрии и генераторов процедурных сцен (§9.2). */
class ObjectViewerModelTest {

    // --- buildSphere ---

    @Test
    fun buildSphereProducesValidIndexedMesh() {
        val mesh = buildSphere(8, 14) { _, _ -> 1.0 }
        assertTrue(mesh.vertices.isNotEmpty(), "no vertices")
        assertTrue(mesh.faces.isNotEmpty(), "no faces")
        val n = mesh.vertices.size
        for (f in mesh.faces) {
            assertTrue(f.a in 0 until n, "face index a=${f.a} out of bounds")
            assertTrue(f.b in 0 until n, "face index b=${f.b} out of bounds")
            assertTrue(f.c in 0 until n, "face index c=${f.c} out of bounds")
        }
        assertTrue(mesh.maxRadius > 0.0, "maxRadius must be positive")
    }

    @Test
    fun buildSphereVertexCountMatchesTopology() {
        val latSegments = 12
        val lonSegments = 20
        val mesh = buildSphere(latSegments, lonSegments) { _, _ -> 1.0 }
        // (latSegments-1) колец по lonSegments вершин + 2 полюса.
        assertEquals((latSegments - 1) * lonSegments + 2, mesh.vertices.size)
    }

    @Test
    fun buildSphereAppliesRadiusAt() {
        val mesh = buildSphere(6, 10) { lat, _ -> if (lat > 0.0) 2.0 else 1.0 }
        val hasLarge = mesh.vertices.any { it.length() > 1.9 }
        val hasSmall = mesh.vertices.any { it.length() < 1.1 }
        assertTrue(hasLarge, "north hemisphere must use radius 2")
        assertTrue(hasSmall, "south hemisphere must use radius 1")
    }

    // --- craterDip ---

    @Test
    fun craterDipIsZeroOutsideRadius() {
        val c = Crater(lat = 0.0, lon = 0.0, radius = 0.2, depth = 0.1)
        assertEquals(0.0, craterDip(0.5, 0.5, c), "far from crater must be zero")
        assertEquals(0.0, craterDip(0.0, 0.25, c), "just outside radius must be zero")
    }

    @Test
    fun craterDipIsNegativeAtCenter() {
        val c = Crater(lat = 0.3, lon = 1.0, radius = 0.2, depth = 0.12)
        assertTrue(craterDip(c.lat, c.lon, c) < 0.0, "crater bowl must dip below the surface")
    }

    // --- genCraters ---

    @Test
    fun genCratersIsDeterministicAndSized() {
        val a = genCraters(DeterministicRng("craters"), 6)
        val b = genCraters(DeterministicRng("craters"), 6)
        assertEquals(a, b, "same seed must produce the same craters")
        assertEquals(6, a.size)
    }

    @Test
    fun genCratersStaysInLatitudeBand() {
        val craters = genCraters(DeterministicRng("craters-band"), 40)
        assertTrue(craters.all { it.lat in -1.3..1.3 }, "craters must stay within the latitude band")
        assertTrue(craters.all { it.radius > 0.0 && it.depth > 0.0 }, "crater radius/depth must be positive")
    }

    // --- spinSpeedFor ---

    @Test
    fun spinSpeedFallsBackForMissingPeriod() {
        assertEquals(DEFAULT_BODY_SPIN, spinSpeedFor(null), "null period must use default")
        assertEquals(DEFAULT_BODY_SPIN, spinSpeedFor(0.0), "zero period must use default")
        assertEquals(DEFAULT_BODY_SPIN, spinSpeedFor(-1.0), "negative period must use default")
    }

    @Test
    fun spinSpeedClampsToVisualRange() {
        assertEquals(0.02, spinSpeedFor(1_000_000.0), "very long period clamps to min")
        assertEquals(1.4, spinSpeedFor(0.1), "very short period clamps to max")
    }

    @Test
    fun spinSpeedDecreasesWithLongerPeriod() {
        val fast = spinSpeedFor(1.0)
        val slow = spinSpeedFor(10.0)
        assertTrue(fast > slow, "shorter period must spin faster")
    }

    // --- randomDirection ---

    @Test
    fun randomDirectionIsUnitLength() {
        val rng = DeterministicRng("dirs")
        repeat(200) {
            val d = randomDirection(rng)
            val len = d.length()
            assertTrue(abs(len - 1.0) < 1e-9, "direction must be unit length, got $len")
        }
    }

    // --- gauss ---

    @Test
    fun gaussIsDeterministic() {
        val a = gauss(DeterministicRng("g"))
        val b = gauss(DeterministicRng("g"))
        assertEquals(a, b, "Box-Muller must be deterministic by seed")
    }

    // --- shiftMesh ---

    @Test
    fun shiftMeshMovesEveryVertex() {
        val mesh = buildSphere(6, 10) { _, _ -> 1.0 }
        val off = P3(1.0, 2.0, 3.0)
        val shifted = shiftMesh(mesh, off)
        for (i in mesh.vertices.indices) {
            assertEquals(mesh.vertices[i] + off, shifted.vertices[i])
        }
    }

    // --- rockyBody ---

    @Test
    fun rockyBodyBuildsIrregularFiniteBody() {
        val body = rockyBody(DeterministicRng("rock"), "id", "asteroid", null)
        assertTrue(body.mesh.vertices.isNotEmpty(), "rocky body must have vertices")
        assertTrue(body.mesh.maxRadius > 0.0, "rocky body maxRadius must be positive")
        assertTrue(body.craters.isNotEmpty(), "rocky body must have craters")
        assertEquals(DEFAULT_BODY_SPIN, body.spinSpeed)
    }
}
