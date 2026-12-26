package com.artemwhite.client.core.domain.spacemap

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements as ModelOrbitalElements
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpaceMapMathTest {

    private fun obj(
        id: String,
        name: String,
        category: ObjectCategory,
        sourceId: String,
        orbitalElements: ModelOrbitalElements? = null,
        parentObjectId: String? = null,
    ) = SpaceObject(
        id = id,
        name = name,
        category = category,
        subcategory = null,
        description = "d",
        sourceId = sourceId,
        sourceType = SourceType.SIMBAD,
        status = ObjectStatus.ACTIVE,
        createdAt = "c",
        updatedAt = "u",
        orbitalElements = orbitalElements,
        parentObjectId = parentObjectId,
    )

    @Test
    fun solarBodyForMatchesBySourceId() {
        val earth = obj("e", "Земля", ObjectCategory.PLANET, "HORIZONS:399")
        assertEquals("Земля", solarBodyFor(earth)?.name)
    }

    @Test
    fun solarBodyForMatchesByName() {
        val mars = obj("m", "Марс", ObjectCategory.PLANET, "CUSTOM:123")
        assertEquals("HORIZONS:499", solarBodyFor(mars)?.sourceId)
    }

    @Test
    fun solarBodyForReturnsNullForUnknown() {
        assertNull(solarBodyFor(obj("x", "Нечто", ObjectCategory.STAR, "SIMBAD:X")))
    }

    @Test
    fun circularOrbitStartsAtSemiMajorAxis() {
        val orbit = OrbitalElements(1.0, 100.0, 0.0, 0.0, 0.0, 0.0)
        val (x, y, z) = heliocentricPosition(0.0, orbit)
        assertEquals(1.0, x, 1e-6)
        assertEquals(0.0, y, 1e-6)
        assertEquals(0.0, z, 1e-6)
    }

    @Test
    fun circularOrbitReversesAfterHalfPeriod() {
        val orbit = OrbitalElements(1.0, 100.0, 0.0, 0.0, 0.0, 0.0)
        val (x, _, _) = heliocentricPosition(50.0, orbit)
        assertEquals(-1.0, x, 1e-6)
    }

    @Test
    fun sunWithoutPeriodSitsAtOrigin() {
        val orbit = OrbitalElements(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        assertEquals(Triple(0.0, 0.0, 0.0), heliocentricPosition(100.0, orbit))
    }

    @Test
    fun radialScaleIsMonotonicAndBounded() {
        val mercury = radialScale(0.387)
        val earth = radialScale(1.0)
        val neptune = radialScale(30.07)
        assertTrue(mercury < earth && earth < neptune)
        assertTrue(neptune <= 0.89)
    }

    @Test
    fun deterministicUnitVectorIsUnitLengthAndStable() {
        val (x, y, z) = deterministicUnitVector("Вега")
        val len = sqrt(x * x + y * y + z * z)
        assertEquals(1.0, len, 1e-6)
        assertEquals(deterministicUnitVector("Вега"), Triple(x, y, z))
    }

    @Test
    fun projectAppliesYawRotation() {
        val camera = Camera(yaw = PI / 2, pitch = 0.0, zoom = 1.0, center = Vec3(0.0, 0.0, 0.0))
        val p = project(Vec3(1.0, 0.0, 0.0), camera)
        assertEquals(0.0, p.x, 1e-6)
        assertEquals(1.0, p.y, 1e-6)
    }

    @Test
    fun projectCentersOnCamera() {
        val camera = Camera(yaw = 0.0, pitch = 0.0, zoom = 1.0, center = Vec3(0.5, 0.5, 0.0))
        val p = project(Vec3(0.5, 0.5, 0.0), camera)
        assertEquals(0.0, p.x, 1e-6)
        assertEquals(0.0, p.y, 1e-6)
    }

    @Test
    fun levelForZoomMapsSolarGalaxyUniverse() {
        assertEquals(0.0, levelForZoom(1.0), 1e-6)
        assertEquals(1.0, levelForZoom(0.5), 1e-6)
        assertEquals(2.0, levelForZoom(1.0 / 3.0), 1e-6)
        assertEquals(0.0, levelForZoom(4.0), 1e-6)
    }

    @Test
    fun toMathRequiresSemiMajorAxisAndPeriod() {
        val full = ModelOrbitalElements(1.0, 0.05, 1.3, 100.5, 273.5, 261.1, 4332.6).toMath()
        assertEquals(1.0, full?.semiMajorAxisAu ?: -1.0, 1e-6)
        assertEquals(4332.6, full?.periodDays ?: -1.0, 1e-6)

        assertNull(ModelOrbitalElements().toMath())
        assertNull(ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = null).toMath())
        assertNull(ModelOrbitalElements(semiMajorAxisAu = null, periodDays = 365.0).toMath())
    }

    @Test
    fun timeWarpSliderRoundTrips() {
        assertEquals(REAL_TIME_DAYS_PER_SECOND, daysPerSecondFromSlider(0.0), 1e-9)
        assertEquals(MAX_DAYS_PER_SECOND, daysPerSecondFromSlider(1.0), 1e-9)
        val mid = daysPerSecondFromSlider(0.5)
        assertEquals(0.5, sliderFromDaysPerSecond(mid), 1e-9)
    }

    @Test
    fun orbitPathWorld3TracesRing() {
        val orbit = OrbitalElements(1.0, 365.25, 0.0, 0.0, 0.0, 0.0)
        val pts = orbitPathWorld3(orbit, segments = 72)
        assertEquals(72, pts.size)
        val r = radialScale(1.0)
        for (p in pts) {
            assertEquals(r, sqrt(p.x * p.x + p.y * p.y), 1e-6)
        }
    }

    @Test
    fun buildMarkersMatchesSolarBodiesAndDeepField() {
        val sun = obj("s", "Солнце", ObjectCategory.STAR, "HORIZONS:10")
        val earth = obj("e", "Земля", ObjectCategory.PLANET, "HORIZONS:399")
        val iss = obj("iss", "МКС", ObjectCategory.SATELLITE, "NORAD:25544")
        val vega = obj("v", "Вега", ObjectCategory.STAR, "SIMBAD:Vega")
        val nebula = obj("n", "Туманность", ObjectCategory.NEBULA, "SIMBAD:M42")

        val markers = buildMarkers(listOf(sun, earth, iss, vega, nebula), days = 0.0, camera = Camera(), showAllSatellites = true)

        assertEquals(MarkerKind.SUN, markers.first { it.objectId == "s" }.kind)
        assertEquals(MarkerKind.PLANET, markers.first { it.objectId == "e" }.kind)
        assertEquals(MarkerKind.SATELLITE, markers.first { it.objectId == "iss" }.kind)
        assertEquals(MarkerKind.STAR, markers.first { it.objectId == "v" }.kind)
        assertEquals(MarkerKind.NEBULA, markers.first { it.objectId == "n" }.kind)

        // Солнце, совпавшее с эталоном, не дублируется как звезда глубокого поля.
        assertEquals(1, markers.count { it.objectId == "s" })
    }

    @Test
    fun layerAlphaHidesDeepFieldWhenZoomedIntoSolarSystem() {
        val solar = obj("e", "Земля", ObjectCategory.PLANET, "HORIZONS:399")
        val star = obj("v", "Вега", ObjectCategory.STAR, "SIMBAD:Vega")
        val nebula = obj("n", "Туманность", ObjectCategory.NEBULA, "SIMBAD:M42")

        // На «солнечном» масштабе глубокое поле скрыто, Солнечная система видна.
        val atSolar = buildMarkers(listOf(solar, star, nebula), 0.0, Camera(zoom = 1.0))
        assertEquals(1.0, atSolar.first { it.objectId == "e" }.alpha, 1e-6)
        assertEquals(0.0, atSolar.first { it.objectId == "v" }.alpha, 1e-6)
        assertEquals(0.0, atSolar.first { it.objectId == "n" }.alpha, 1e-6)

        // На «галактическом» масштабе — кроссфейд между слоями.
        val atGalaxy = buildMarkers(listOf(solar, star, nebula), 0.0, Camera(zoom = 0.5))
        // Солнце/планеты не гаснут ниже 0.6 (minAlphaForKind), звёзды кроссфейдятся до 0.5.
        assertEquals(0.6, atGalaxy.first { it.objectId == "e" }.alpha, 1e-6)
        assertEquals(0.5, atGalaxy.first { it.objectId == "v" }.alpha, 1e-6)

        // На «вселенском» масштабе глубокое поле полностью видно.
        val atUniverse = buildMarkers(listOf(nebula), 0.0, Camera(zoom = 1.0 / 3.0))
        assertEquals(1.0, atUniverse.first { it.objectId == "n" }.alpha, 1e-6)
    }

    @Test
    fun focusObjectStaysVisibleAcrossZoom() {
        val star = obj("v", "Вега", ObjectCategory.STAR, "SIMBAD:Vega")
        // Глубокое поле на «солнечном» масштабе скрыто (alpha 0), но фокусный объект
        // приподнимается до 0.95 и остаётся видимым.
        val markers = buildMarkers(listOf(star), days = 0.0, camera = Camera(zoom = 1.0), focusObjectId = "v")
        assertEquals(0.95, markers.first { it.objectId == "v" }.alpha, 1e-6)
    }

    @Test
    fun solarBodiesNeverHiddenByZoom() {
        // Регрессия «объекты исчезают в кластерах»: число видимых маркеров Солнца и планет
        // инвариантно к зуму, и ни одно тело не гаснет ниже minAlphaForKind. Раньше на
        // отдалении/приближении Солнце и планеты пропадали из-за субпиксельного отсечения.
        for (zoom in listOf(1.0, 0.5, 0.35, 0.2, 2.0, 5.0)) {
            val markers = buildMarkers(emptyList(), days = 0.0, camera = Camera(zoom = zoom))
            val sun = markers.filter { it.kind == MarkerKind.SUN }
            val planets = markers.filter { it.kind == MarkerKind.PLANET }
            assertEquals(1, sun.size, "Солнце пропало при zoom $zoom")
            assertEquals(8, planets.size, "Планеты пропали при zoom $zoom")
            sun.forEach { assertTrue(it.alpha >= minAlphaForKind(MarkerKind.SUN), "Солнце гаснет при zoom $zoom: ${it.alpha}") }
            planets.forEach { assertTrue(it.alpha >= minAlphaForKind(MarkerKind.PLANET), "Планета гаснет при zoom $zoom: ${it.alpha}") }
        }
    }

    @Test
    fun projectionIsFiniteAcrossZoomAndCamera() {
        // Регрессия «объекты исчезают при ресайзе/зуме»: проекция всегда даёт конечные
        // координаты (без NaN/Infinity) на всём диапазоне зума и поворотов камеры.
        for (zoom in listOf(0.05, 0.2, 0.35, 1.0, 4.0, 10.0, 100.0)) {
            for (yaw in listOf(0.0, 1.0, 6.0)) {
                for (pitch in listOf(0.0, 0.5, 1.5)) {
                    val camera = Camera(yaw = yaw, pitch = pitch, zoom = zoom, center = Vec3(0.0, 0.0, 0.0))
                    val p = project(Vec3(0.0685, 0.0, 0.0), camera)
                    assertTrue(p.x.isFinite() && p.y.isFinite() && p.depth.isFinite(), "не-конечная проекция при zoom $zoom")
                }
            }
        }
    }

    @Test
    fun beltWorldPointIsDeterministicAndInsideUnitCircle() {
        val a = beltWorldPoint("Церера", 10.0)
        val b = beltWorldPoint("Церера", 10.0)

        assertEquals(a, b)
        assertTrue(a.x * a.x + a.y * a.y <= 1.0)
    }

    @Test
    fun buildMarkersMapsImportedCategoriesToKinds() {
        val moon = obj("moon", "Луна", ObjectCategory.MOON, "HORIZONS:301")
        val asteroid = obj("ast", "Церера", ObjectCategory.ASTEROID, "NEOWS:1")
        val comet = obj("com", "1P/Галлея", ObjectCategory.COMET, "NEOWS:2")
        val exoplanet = obj("exo", "HD 209458 b", ObjectCategory.EXOPLANET, "EXOPLANET:1")

        val markers = buildMarkers(listOf(moon, asteroid, comet, exoplanet), days = 0.0, camera = Camera())

        assertEquals(MarkerKind.MOON, markers.first { it.objectId == "moon" }.kind)
        assertEquals(MarkerKind.ASTEROID, markers.first { it.objectId == "ast" }.kind)
        assertEquals(MarkerKind.COMET, markers.first { it.objectId == "com" }.kind)
        assertEquals(MarkerKind.EXOPLANET, markers.first { it.objectId == "exo" }.kind)
    }

    @Test
    fun buildMarkersUsesOrbitalElementsForAsteroid() {
        val ast =
            obj(
                "a",
                "Церера",
                ObjectCategory.ASTEROID,
                "SBDB:1",
                orbitalElements =
                    ModelOrbitalElements(
                        semiMajorAxisAu = 2.77,
                        periodDays = 1681.0,
                        eccentricity = 0.076,
                        inclinationDeg = 10.6,
                        nodeDeg = 80.3,
                        argumentOfPeriapsisDeg = 73.0,
                        meanAnomalyDeg = 0.0,
                    ),
            )

        // Без наклона камеры позиция в момент 0 — (radialScale(a), 0, ...).
        val marker = buildMarkers(listOf(ast), 0.0, Camera(yaw = 0.0, pitch = 0.0, zoom = 1.0)).first { it.objectId == "a" }

        assertEquals(radialScale(2.77), marker.x, 1e-6)
        assertEquals(0.0, marker.y, 1e-6)
    }

    @Test
    fun focusZoomZoomsInOnEveryKindAndStaysInCameraRange() {
        val satellite = obj("iss", "МКС", ObjectCategory.SATELLITE, "NORAD:25544")
        val moon = obj("moon", "Луна", ObjectCategory.MOON, "HORIZONS:301")
        val planet = obj("e", "Земля", ObjectCategory.PLANET, "HORIZONS:399")
        val star = obj("v", "Вега", ObjectCategory.STAR, "SIMBAD:Vega")
        val asteroid = obj("a", "Церера", ObjectCategory.ASTEROID, "NEOWS:1")
        val comet = obj("c", "1P/Галлея", ObjectCategory.COMET, "NEOWS:2")

        // Спутники/луны приближаем сильнее всего: тесное кольцо должно разойтись.
        assertEquals(8.0, focusZoomFor(satellite), 1e-9)
        assertEquals(8.0, focusZoomFor(moon), 1e-9)
        // Планеты и Солнце/звёзды тоже «раскрываются» (больше 1.0).
        assertTrue(focusZoomFor(planet) > 1.0)
        assertTrue(focusZoomFor(star) > 1.0)
        // Астероиды/кометы — между планетами и спутниками.
        assertTrue(focusZoomFor(asteroid) > focusZoomFor(planet))
        assertTrue(focusZoomFor(asteroid) < 8.0)
        // Все значения в диапазоне камеры (0.2..40).
        assertTrue(focusZoomFor(comet) in 0.2..40.0)
    }

    @Test
    fun buildMarkersFiltersMassObjectsByFractionDeterministically() {
        val asteroids = (0 until 20).map { i -> obj("ast$i", "Астероид $i", ObjectCategory.ASTEROID, "NEOWS:$i") }
        val sun = obj("s", "Солнце", ObjectCategory.STAR, "HORIZONS:10")
        val input = asteroids + sun

        // 100% — все массовые тела на месте.
        assertEquals(20, buildMarkers(input, 0.0, Camera(), objectFractions = mapOf(MarkerKind.ASTEROID to 1.0)).count { it.objectId?.startsWith("ast") == true })
        // 0% — ни одного массового тела, но Солнце (эталон) остаётся.
        val none = buildMarkers(input, 0.0, Camera(), objectFractions = mapOf(MarkerKind.ASTEROID to 0.0))
        assertEquals(0, none.count { it.objectId?.startsWith("ast") == true })
        assertEquals(1, none.count { it.objectId == "s" })

        // Фокусный объект виден даже при 0% — иначе тап/навигация ломались бы.
        val focus = buildMarkers(input, 0.0, Camera(), focusObjectId = "ast3", objectFractions = mapOf(MarkerKind.ASTEROID to 0.0))
        assertEquals(1, focus.count { it.objectId == "ast3" })

        // Доля детерминирована по id: один и тот же набор при повторных вызовах.
        fun visibleAt(f: Double) =
            buildMarkers(input, 0.0, Camera(), objectFractions = mapOf(MarkerKind.ASTEROID to f))
                .filter { it.objectId?.startsWith("ast") == true }
                .map { it.objectId }.toSet()
        assertEquals(visibleAt(0.5), visibleAt(0.5))
        assertTrue(visibleAt(0.5).isNotEmpty() && visibleAt(0.5).size < 20)
    }

    @Test
    fun buildMarkersPlacesMoonAroundParentPlanet() {
        val earth = obj("e", "Земля", ObjectCategory.PLANET, "HORIZONS:399")
        val moon =
            obj(
                "m",
                "Луна",
                ObjectCategory.MOON,
                "HORIZONS:301",
                parentObjectId = "e",
                orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 0.00257, periodDays = 27.322, meanAnomalyDeg = 120.0),
            )

        val markers = buildMarkers(listOf(earth, moon), 0.0, Camera(yaw = 0.0, pitch = 0.0, zoom = 1.0))
        val e = markers.first { it.objectId == "e" }
        val m = markers.first { it.objectId == "m" }

        val d = sqrt((m.x - e.x) * (m.x - e.x) + (m.y - e.y) * (m.y - e.y))
        assertEquals(0.045, d, 1e-6)
    }

    @Test
    fun radialScaleKeepsOuterRingAtMarginAndInnerRingAboveFloor() {
        // Нептун (a = A_MAX) остаётся ровно на RADIAL_MARGIN — вся система в обзоре.
        assertEquals(0.88, radialScale(A_MAX), 1e-9)
        // Минимальный зазор не даёт внутренней орбите (Меркурию) схлопнуться к Солнцу.
        assertTrue(radialScale(0.387) >= 0.10)
        // И шкала по-прежнему монотонна.
        assertTrue(radialScale(0.387) < radialScale(1.0) && radialScale(1.0) < radialScale(A_MAX))
    }

    @Test
    fun layerAlphaCrossfadesSolarAndDeepField() {
        assertEquals(1.0, layerAlpha(MarkerKind.PLANET, 0f), 1e-6)
        assertEquals(0.0, layerAlpha(MarkerKind.STAR, 0f), 1e-6)
        assertEquals(0.5, layerAlpha(MarkerKind.PLANET, 1f), 1e-6)
        assertEquals(0.5, layerAlpha(MarkerKind.STAR, 1f), 1e-6)
        assertEquals(0.0, layerAlpha(MarkerKind.PLANET, 2f), 1e-6)
        assertEquals(1.0, layerAlpha(MarkerKind.STAR, 2f), 1e-6)
    }

    @Test
    fun kindDetailFadesInMoonsAndSatellitesWithZoom() {
        assertEquals(0.35, kindDetail(MarkerKind.MOON, 1.0), 1e-6)
        assertEquals(1.0, kindDetail(MarkerKind.MOON, 2.0), 1e-6)
        assertEquals(0.35, kindDetail(MarkerKind.SATELLITE, 1.0), 1e-6)
        // Прочие типы видны всегда.
        assertEquals(1.0, kindDetail(MarkerKind.PLANET, 1.0), 1e-6)
    }

    @Test
    fun screenGridBucketsAndRetrievesNearbyMarkers() {
        val grid = ScreenGrid(64f)
        val m = Marker("a", "a", 0.0, 0.0, 0.0, ObjectCategory.STAR, MarkerKind.STAR, 0.009, 1.0)
        grid.insert(10f, 10f, m)

        assertTrue(grid.markersNear(12f, 12f, cellRadius = 1).any { it.objectId == "a" })
        assertTrue(grid.markersNear(1000f, 1000f, cellRadius = 1).isEmpty())
    }

    @Test
    fun screenGridBoundsCulling() {
        val grid = ScreenGrid(64f)
        val inCell = Marker("a", "a", 0.0, 0.0, 0.0, ObjectCategory.STAR, MarkerKind.STAR, 0.009, 1.0)
        val outCell = Marker("b", "b", 0.0, 0.0, 0.0, ObjectCategory.STAR, MarkerKind.STAR, 0.009, 1.0)
        grid.insert(10f, 10f, inCell)
        grid.insert(500f, 500f, outCell)

        val inBounds = grid.markersInBounds(0f, 0f, 100f, 100f)
        assertTrue(inBounds.any { it.objectId == "a" })
        assertTrue(inBounds.none { it.objectId == "b" })
    }

    // --- nearestHitMarker (hit-test по экрану) ---

    @Test
    fun nearestHitMarkerPicksClosestMarker() {
        // unit = 100 px/норм.ед. → минимум попадания 10 px = 0.1 норм.ед.
        val near = Marker("near", "n", 0.0, 0.0, 1.0, ObjectCategory.STAR, MarkerKind.STAR, 0.05, 1.0)
        val far = Marker("far", "f", 0.3, 0.0, 1.0, ObjectCategory.STAR, MarkerKind.STAR, 0.05, 1.0)
        assertEquals("near", nearestHitMarker(listOf(far, near), 0.02, 0.0, unit = 100f)?.objectId)
    }

    @Test
    fun nearestHitMarkerEnforcesMinimumTenPixelRadius() {
        // radius×1.5 ≈ 1.5 px — меньше минимума 10 px: точка всё равно кликабельна в 10 px.
        val m = Marker("m", "m", 0.0, 0.0, 1.0, ObjectCategory.STAR, MarkerKind.STAR, 0.01, 1.0)
        assertEquals("m", nearestHitMarker(listOf(m), 0.08, 0.0, unit = 100f)?.objectId) // 8 px — попал
        assertNull(nearestHitMarker(listOf(m), 0.3, 0.0, unit = 100f)) // 30 px — мимо
    }

    @Test
    fun nearestHitMarkerTiePrefersNearestToCamera() {
        // Совпавшие по экрану маркеры: побеждает ближе к камере (больше depth), в любом порядке вставки.
        val far = Marker("far", "f", 0.0, 0.0, 1.0, ObjectCategory.STAR, MarkerKind.STAR, 0.05, 1.0)
        val near = Marker("near", "n", 0.0, 0.0, 5.0, ObjectCategory.STAR, MarkerKind.STAR, 0.05, 1.0)
        assertEquals("near", nearestHitMarker(listOf(far, near), 0.0, 0.0, unit = 100f)?.objectId)
        assertEquals("near", nearestHitMarker(listOf(near, far), 0.0, 0.0, unit = 100f)?.objectId)
    }

}
