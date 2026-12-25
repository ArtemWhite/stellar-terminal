package com.artemwhite.client.adapters.driving.ui.components

import com.artemwhite.client.core.domain.spacemap.Marker
import com.artemwhite.client.core.domain.spacemap.MarkerKind
import com.artemwhite.client.core.domain.spacemap.SpaceObjectIndex
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.testutil.sampleSpaceObject
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Характеризационные тесты фильтра отображения маркеров (статус + категории),
 * привязывающие текущие правила: крупные тела (Солнце/планеты) не скрываются
 * фильтром категорий, маленькие — скрываются, если их категория не выбрана.
 */
class VisibilityFilterTest {

    private fun marker(
        objectId: String = "a",
        category: ObjectCategory = ObjectCategory.STAR,
        kind: MarkerKind = MarkerKind.STAR,
    ) = Marker(
        objectId = objectId,
        label = "A",
        x = 0.0,
        y = 0.0,
        depth = 0.0,
        category = category,
        kind = kind,
        radius = 0.01,
        alpha = 1.0,
    )

    @Test
    fun emptyFiltersKeepEverything() {
        val m = marker()
        assertTrue(markerVisibleByFilter(m, SpaceObjectIndex.of(emptyList()), null, emptySet()))
    }

    @Test
    fun statusFilterHidesNonMatchingStatus() {
        val idx = SpaceObjectIndex.of(listOf(sampleSpaceObject(id = "a", status = ObjectStatus.ACTIVE)))
        val m = marker(objectId = "a")
        assertTrue(markerVisibleByFilter(m, idx, ObjectStatus.ACTIVE, emptySet()))
        assertFalse(markerVisibleByFilter(m, idx, ObjectStatus.DECAYED, emptySet()))
    }

    @Test
    fun statusFilterIgnoresMarkersWithoutCatalogEntry() {
        val idx = SpaceObjectIndex.of(emptyList())
        val m = marker(objectId = "missing")
        assertTrue(markerVisibleByFilter(m, idx, ObjectStatus.DECAYED, emptySet()))
    }

    @Test
    fun categoryFilterHidesSmallBodiesOutsideSelection() {
        val idx = SpaceObjectIndex.of(emptyList())
        val star = marker(category = ObjectCategory.STAR, kind = MarkerKind.STAR)
        assertFalse(markerVisibleByFilter(star, idx, null, setOf(ObjectCategory.PLANET)))
    }

    @Test
    fun categoryFilterKeepsBigBodiesAlways() {
        val idx = SpaceObjectIndex.of(emptyList())
        val sun = marker(category = ObjectCategory.STAR, kind = MarkerKind.SUN)
        val planet = marker(category = ObjectCategory.PLANET, kind = MarkerKind.PLANET)
        assertTrue(markerVisibleByFilter(sun, idx, null, setOf(ObjectCategory.PLANET)))
        assertTrue(markerVisibleByFilter(planet, idx, null, setOf(ObjectCategory.PLANET)))
    }

    @Test
    fun categoryFilterKeepsSelectedCategory() {
        val idx = SpaceObjectIndex.of(emptyList())
        val star = marker(category = ObjectCategory.STAR, kind = MarkerKind.STAR)
        assertTrue(markerVisibleByFilter(star, idx, null, setOf(ObjectCategory.STAR)))
    }
}
