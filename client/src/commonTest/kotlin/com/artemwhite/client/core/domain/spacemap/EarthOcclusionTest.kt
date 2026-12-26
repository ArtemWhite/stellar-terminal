package com.artemwhite.client.core.domain.spacemap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Тесты затенения спутников непрозрачным телом Земли (Block 2): чистая математика
 * [pointOccludedByEarth] и [clipSegmentByEarth] поверх проекции камеры.
 *
 * Используем камеру-тождество (yaw = 0, pitch = 0, zoom = 1, центр = 0): тогда
 * project(Vec3(x,y,z)) == NormPoint(x, y, depth = z), а экранный радиус Земли равен
 * EARTH_RADIUS. Это делает проверки наглядными: глубина == z, экранная позиция == (x, y).
 */
class EarthOcclusionTest {

    private val identityCamera = Camera(yaw = 0.0, pitch = 0.0, zoom = 1.0, center = Vec3(0.0, 0.0, 0.0))
    private val earth = Vec3(0.0, 0.0, 0.0)

    // --- pointOccludedByEarth ---

    @Test
    fun pointBeforeEarthIsNotOccluded() {
        // Глубина меньше (ближе к камере) центра Земли — точка спереди, видна.
        assertFalse(pointOccludedByEarth(depth = -1.0, earthDepth = 0.0, screenDist = 0.0, earthScreenR = EARTH_RADIUS))
    }

    @Test
    fun pointBehindInsideDiscIsOccluded() {
        // За центром Земли и внутри её экранного диска — полностью заслонена.
        assertTrue(pointOccludedByEarth(depth = 0.5, earthDepth = 0.0, screenDist = 0.0, earthScreenR = EARTH_RADIUS))
    }

    @Test
    fun pointBehindOutsideDiscIsLimbNotOccluded() {
        // За центром, но далеко за краем диска — видна вокруг лимба, НЕ считается заслонённой.
        assertFalse(pointOccludedByEarth(depth = 0.5, earthDepth = 0.0, screenDist = 0.1, earthScreenR = EARTH_RADIUS))
    }

    // --- clipSegmentByEarth ---

    @Test
    fun clipSegmentThroughLimbReturnsOneVisibleSubsegment() {
        // Отрезок от точки позади Земли внутри диска (заслонена) к точке далеко сбоку
        // (видна за лимбом): остаётся один видимый под-отрезок от выхода из диска до b.
        val a = Vec3(0.0, 0.0, 0.5)
        val b = Vec3(1.0, 0.0, 0.5)
        val segments = clipSegmentByEarth(a, b, identityCamera, earth)

        assertEquals(1, segments.size)
        val (va, vb) = segments[0]
        assertEquals(EARTH_RADIUS, va.x, 1e-9) // точка выхода из диска
        assertEquals(0.0, va.y, 1e-9)
        assertEquals(0.5, va.z, 1e-9)
        assertEquals(b, vb)
    }

    @Test
    fun clipSegmentFullyInFrontIsUnchanged() {
        val a = Vec3(0.0, 0.0, -1.0)
        val b = Vec3(1.0, 0.0, -1.0)
        val segments = clipSegmentByEarth(a, b, identityCamera, earth)
        assertEquals(1, segments.size)
        assertEquals(a to b, segments[0])
    }

    @Test
    fun clipSegmentFullyOccludedIsEmpty() {
        // Весь отрезок позади Земли внутри диска — ничего не видно.
        val a = Vec3(0.0, 0.0, 0.5)
        val b = Vec3(0.005, 0.0, 0.5)
        assertTrue(clipSegmentByEarth(a, b, identityCamera, earth).isEmpty())
    }

    @Test
    fun clipSegmentDegenerateHasNoNaN() {
        // Вырожденный отрезок (a == b): спереди — возвращается как есть, за диском — пусто,
        // и ни в одном из случаев в координатах не появляется NaN.
        val front = Vec3(1.0, 0.0, -1.0)
        val frontSegments = clipSegmentByEarth(front, front, identityCamera, earth)
        assertEquals(1, frontSegments.size)
        assertEquals(front, frontSegments[0].first)
        assertFalse(frontSegments[0].first.x.isNaN())

        val behind = Vec3(0.0, 0.0, 0.5)
        assertTrue(clipSegmentByEarth(behind, behind, identityCamera, earth).isEmpty())
    }
}
