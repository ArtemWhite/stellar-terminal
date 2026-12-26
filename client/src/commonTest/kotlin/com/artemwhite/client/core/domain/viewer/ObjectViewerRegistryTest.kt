package com.artemwhite.client.core.domain.viewer

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Чистые тесты регистра процедурных построителей (§9.2). */
class ObjectViewerRegistryTest {

    private val nonSatellite = listOf(
        ObjectCategory.EXOPLANET,
        ObjectCategory.STAR,
        ObjectCategory.PLANET,
        ObjectCategory.MOON,
        ObjectCategory.NEBULA,
        ObjectCategory.GALAXY,
        ObjectCategory.ASTEROID,
        ObjectCategory.COMET,
    )

    @Test
    fun everyNonSatelliteCategoryHasABuilder() {
        for (category in nonSatellite) {
            assertNotNull(ObjectViewerRegistry.builderFor(category), "no builder for $category")
        }
    }

    @Test
    fun satelliteHasNoBuilderAndFallsBackToNeutralModel() {
        assertNull(ObjectViewerRegistry.builderFor(ObjectCategory.SATELLITE))
        val model = ObjectViewerRegistry.build(obj("sat-1", ObjectCategory.SATELLITE))
        assertTrue(model is NeutralModel, "satellite must not go through the viewer registry")
    }

    @Test
    fun buildReturnsExpectedModelPerCategory() {
        assertTrue(ObjectViewerRegistry.build(obj("e", ObjectCategory.EXOPLANET)) is BallModel)
        assertTrue(ObjectViewerRegistry.build(obj("s", ObjectCategory.STAR)) is StarModel)
        assertTrue(ObjectViewerRegistry.build(obj("p", ObjectCategory.PLANET)) is BallModel)
        assertTrue(ObjectViewerRegistry.build(obj("m", ObjectCategory.MOON)) is BallModel)
        assertTrue(ObjectViewerRegistry.build(obj("n", ObjectCategory.NEBULA)) is NebulaModel)
        assertTrue(ObjectViewerRegistry.build(obj("g", ObjectCategory.GALAXY)) is GalaxyModel)
        assertTrue(ObjectViewerRegistry.build(obj("a", ObjectCategory.ASTEROID)) is RockyBodyModel)
        assertTrue(ObjectViewerRegistry.build(obj("c", ObjectCategory.COMET)) is CometModel)
    }

    @Test
    fun buildIsDeterministicByObjectId() {
        for (category in nonSatellite) {
            val a = ObjectViewerRegistry.build(obj("id-1", category))
            val b = ObjectViewerRegistry.build(obj("id-1", category))
            assertEquals(a, b, "build must be deterministic for $category")
        }
    }

    @Test
    fun differentIdsProduceDifferentPointClouds() {
        val nebulaA = ObjectViewerRegistry.build(obj("n-1", ObjectCategory.NEBULA)) as NebulaModel
        val nebulaB = ObjectViewerRegistry.build(obj("n-2", ObjectCategory.NEBULA)) as NebulaModel
        assertTrue(nebulaA.particles != nebulaB.particles, "nebula particles must differ by id")

        val galaxyA = ObjectViewerRegistry.build(obj("g-1", ObjectCategory.GALAXY)) as GalaxyModel
        val galaxyB = ObjectViewerRegistry.build(obj("g-2", ObjectCategory.GALAXY)) as GalaxyModel
        assertTrue(galaxyA.points != galaxyB.points, "galaxy points must differ by id")
    }

    @Test
    fun everyCategoryBuildsNonEmptyFiniteModel() {
        for (category in nonSatellite) {
            val m = ObjectViewerRegistry.build(obj("obj", category))
            assertTrue(m.maxRadius > 0.0, "maxRadius must be positive for $category")
            when (m) {
                is BallModel -> assertTrue(m.mesh.vertices.isNotEmpty(), "ball mesh empty for $category")
                is StarModel -> assertTrue(m.prominences.isNotEmpty(), "no prominences for $category")
                is NebulaModel -> assertTrue(m.particles.isNotEmpty(), "no particles for $category")
                is GalaxyModel -> assertTrue(m.points.isNotEmpty(), "no points for $category")
                is RockyBodyModel -> assertTrue(m.mesh.vertices.isNotEmpty(), "rocky mesh empty for $category")
                is CometModel -> assertTrue(m.tail.particles.isNotEmpty(), "no tail particles for $category")
                is NeutralModel -> error("unexpected neutral model for $category")
            }
        }
    }

    @Test
    fun periodDaysReachesSpinSpeed() {
        val fast = ObjectViewerRegistry.build(obj("e-fast", ObjectCategory.EXOPLANET, periodDays = 1.0)) as BallModel
        val slow = ObjectViewerRegistry.build(obj("e-slow", ObjectCategory.EXOPLANET, periodDays = 300.0)) as BallModel
        assertTrue(fast.spinSpeed > slow.spinSpeed, "shorter period must spin faster")
    }

    @Test
    fun planetCanBeGasGiantOrRockyButAlwaysFinite() {
        // По разным id генератор выбирает газовый гигант (кольца) или каменистую планету (кратеры);
        // в любом случае сцена конечна и корректна.
        var sawRings = false
        var sawCraters = false
        for (i in 1..24) {
            val m = ObjectViewerRegistry.build(obj("p-$i", ObjectCategory.PLANET)) as BallModel
            assertTrue(m.mesh.maxRadius > 0.0, "planet must be finite")
            if (m.rings.isNotEmpty()) sawRings = true
            if (m.craters.isNotEmpty()) sawCraters = true
        }
        assertTrue(sawRings, "expected at least one gas giant with rings")
        assertTrue(sawCraters, "expected at least one rocky planet with craters")
    }

    private fun obj(id: String, category: ObjectCategory, periodDays: Double? = null): SpaceObject =
        SpaceObject(
            id = id,
            name = "Object $id",
            category = category,
            description = "",
            sourceId = "test",
            sourceType = SourceType.MANUAL,
            status = ObjectStatus.ACTIVE,
            createdAt = "",
            updatedAt = "",
            orbitalElements = OrbitalElements(periodDays = periodDays),
        )
}
