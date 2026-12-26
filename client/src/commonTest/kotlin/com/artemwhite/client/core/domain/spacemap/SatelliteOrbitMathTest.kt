package com.artemwhite.client.core.domain.spacemap

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.OrbitalElements as ModelOrbitalElements
import com.artemwhite.client.testutil.sampleSpaceObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Характеризационные тесты позиционной математики спутников: привязывают текущий
 * радиус оболочки (перекалиброванную шкалу по периоду), спецификацию орбиты,
 * точки/кольца орбиты, волну проявления и мировые позиции для рендера.
 */
class SatelliteOrbitMathTest {

    // --- satelliteOrbitRadiusFromPeriod ---

    @Test
    fun satelliteRadiusFallsBackOnMissingOrNonPositivePeriod() {
        assertEquals(SATELLITE_RING, satelliteOrbitRadiusFromPeriod(null), 1e-9)
        assertEquals(SATELLITE_RING, satelliteOrbitRadiusFromPeriod(0.0), 1e-9)
        assertEquals(SATELLITE_RING, satelliteOrbitRadiusFromPeriod(-1.0), 1e-9)
    }

    @Test
    fun satelliteRadiusScalesWithPeriodAndClamps() {
        val leo = satelliteOrbitRadiusFromPeriod(0.06) // LEO_PERIOD_DAYS → k = ORBIT_SHELL_K_MIN
        val geo = satelliteOrbitRadiusFromPeriod(1.0) // GEO_PERIOD_DAYS → k = ORBIT_SHELL_K_GEO
        assertEquals(EARTH_RADIUS * ORBIT_SHELL_BASE * ORBIT_SHELL_K_MIN, leo, 1e-9)
        assertEquals(SATELLITE_RING_MAX, geo, 1e-9)
        assertTrue(leo < satelliteOrbitRadiusFromPeriod(0.5))
        assertTrue(satelliteOrbitRadiusFromPeriod(0.5) < geo)
        // Период выше GEO — кламп на максимум.
        assertEquals(SATELLITE_RING_MAX, satelliteOrbitRadiusFromPeriod(10000.0), 1e-9)
    }

    // --- satelliteOrbitSpecFor ---

    @Test
    fun orbitSpecFromElementsIsNotSimulated() {
        val iss = sampleSpaceObject(
            id = "iss",
            name = "МКС",
            orbitalElements = ModelOrbitalElements(
                semiMajorAxisAu = 1.0,
                periodDays = 1.0,
                eccentricity = 0.0005,
                inclinationDeg = 51.6,
            ),
        )
        val spec = satelliteOrbitSpecFor(iss)
        assertFalse(spec.simulated)
        assertEquals(51.6, spec.inclinationDeg, 1e-9)
        assertEquals(0.0005, spec.eccentricity, 1e-9)
        assertEquals(SATELLITE_RING_MAX, spec.radius, 1e-9)
        assertEquals(1.0, spec.periodDays, 1e-9)
    }

    @Test
    fun orbitSpecWithoutElementsIsSimulatedAndDeterministic() {
        val iss = sampleSpaceObject(id = "iss", name = "МКС")
        val a = satelliteOrbitSpecFor(iss)
        val b = satelliteOrbitSpecFor(iss)
        assertTrue(a.simulated)
        assertEquals(a, b)
        val low = EARTH_RADIUS * ORBIT_SHELL_BASE * ORBIT_SHELL_K_MIN
        val high = EARTH_RADIUS * ORBIT_SHELL_BASE * ORBIT_SHELL_K_MAX
        assertTrue(a.radius in low..high)
        assertTrue(a.eccentricity in 0.0..0.06)
    }

    @Test
    fun orbitSpecWithoutInclinationUsesDeterministicPlane() {
        // Бэкенд CelesTrak не отдаёт наклонение/узел/эксцентриситет: для таких спутников
        // плоскость орбиты выводится детерминированно, а не схлопывается в экватор (inc = 0).
        val a = sampleSpaceObject(
            id = "sat-1",
            name = "SAT 1",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 0.06),
        )
        val b = sampleSpaceObject(
            id = "sat-2",
            name = "SAT 2",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 0.06),
        )
        val specA = satelliteOrbitSpecFor(a)
        val specB = satelliteOrbitSpecFor(b)

        assertFalse(specA.simulated) // высота реальна (период), плоскость — оценка
        assertTrue(specA.inclinationDeg != 0.0)
        assertTrue(specA.nodeDeg in 0.0..360.0)
        assertTrue(specA.eccentricity in 0.0..0.06)
        // Детерминировано: тот же id — та же плоскость; разные id — разные орбиты.
        assertEquals(specA, satelliteOrbitSpecFor(a))
        assertNotEquals(specA, specB)
    }

    @Test
    fun orbitSpecGeoSatelliteWithoutInclinationLeavesEquatorialPlane() {
        // GEO-спутник (период ~1 сут) без реального наклонения больше НЕ остаётся у
        // экватора: базовое наклонение 45° (плюс детерминированный разброс ±10°) разносит
        // GEO-плоскости в объёмный пояс, а не сливает их в один экваториальный тор.
        val geo = sampleSpaceObject(
            id = "geo-1",
            name = "GEO 1",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 1.0),
        )
        val spec = satelliteOrbitSpecFor(geo)
        assertFalse(spec.simulated)
        assertTrue(spec.inclinationDeg > 20.0) // base 45 ± 10
        assertEquals(SATELLITE_RING_MAX, spec.radius, 1e-9)
    }

    // --- satellitePoint3 / satelliteOrbitPath3 ---

    @Test
    fun satellitePoint3TracesCircleAroundEarth() {
        val spec = SatelliteOrbitSpec(
            radius = 1.0,
            inclinationDeg = 0.0,
            nodeDeg = 0.0,
            eccentricity = 0.0,
            phaseRad = 0.0,
            periodDays = 1.0,
            simulated = false,
        )
        val earth = Vec3(0.0, 0.0, 0.0)

        val p0 = satellitePoint3(spec, 0.0, earth)
        assertEquals(1.0, p0.x, 1e-9)
        assertEquals(0.0, p0.y, 1e-9)
        assertEquals(0.0, p0.z, 1e-9)

        val pQuarter = satellitePoint3(spec, 0.25, earth)
        assertEquals(0.0, pQuarter.x, 1e-9)
        assertEquals(1.0, pQuarter.y, 1e-9)
        assertEquals(0.0, pQuarter.z, 1e-9)
    }

    @Test
    fun satelliteOrbitPath3FormsRingAroundEarth() {
        val spec = SatelliteOrbitSpec(
            radius = 1.0,
            inclinationDeg = 0.0,
            nodeDeg = 0.0,
            eccentricity = 0.0,
            phaseRad = 0.0,
            periodDays = 1.0,
            simulated = false,
        )
        val earth = Vec3(2.0, 3.0, 0.0)
        val points = satelliteOrbitPath3(spec, earth, segments = 48)
        assertEquals(48, points.size)
        for (p in points) assertEquals(1.0, (p - earth).length(), 1e-9)
    }

    @Test
    fun satellitePoint3TiltsPolarOrbitOutOfEquatorialPlane() {
        // Полярная орбита (inc = 90°) в четверти витка проходит над полюсом (z = r), а не
        // остаётся на экваториальном круге (y = r), как в старой формуле.
        val spec = SatelliteOrbitSpec(
            radius = 1.0,
            inclinationDeg = 90.0,
            nodeDeg = 0.0,
            eccentricity = 0.0,
            phaseRad = 0.0,
            periodDays = 1.0,
            simulated = false,
        )
        val p = satellitePoint3(spec, 0.25, Vec3(0.0, 0.0, 0.0)) // m = π/2
        assertEquals(0.0, p.x, 1e-9)
        assertEquals(0.0, p.y, 1e-9)
        assertEquals(1.0, p.z, 1e-9)
    }

    @Test
    fun satellitePoint3AndPathStayOnInclinedSphere() {
        // Наклонённая орбита (53°, RAAN 37°) остаётся на сфере радиуса r и покидает
        // экваториальную плоскость (есть точки выше и ниже z = 0).
        val spec = SatelliteOrbitSpec(
            radius = 2.5,
            inclinationDeg = 53.0,
            nodeDeg = 37.0,
            eccentricity = 0.0,
            phaseRad = 0.0,
            periodDays = 1.0,
            simulated = false,
        )
        val earth = Vec3(0.0, 0.0, 0.0)
        for (d in 0..8) {
            assertEquals(2.5, satellitePoint3(spec, d / 8.0, earth).length(), 1e-9)
        }
        val path = satelliteOrbitPath3(spec, earth, segments = 48)
        assertTrue(path.all { (it - earth).length() in (2.5 - 1e-9)..(2.5 + 1e-9) })
        assertTrue(path.any { it.z > 1.0 })
        assertTrue(path.any { it.z < -1.0 })
    }

    // --- revealWave ---

    @Test
    fun revealWaveSweepsFromEarthOutward() {
        assertEquals(0.0, revealWave(ORBIT_SHELL_MAX_RADIUS, 0.0), 1e-9)
        assertEquals(1.0, revealWave(0.0, 1.0), 1e-9)
        // При фиксированном радиусе проявление монотонно растёт с прогрессом волны t.
        assertTrue(revealWave(0.02, 0.3) < revealWave(0.02, 0.6))
        // Ближние орбиты проявляются не позже дальних (монотонно по радиусу).
        assertTrue(revealWave(0.023, 0.5) >= revealWave(0.028, 0.5))
    }

    // --- настраиваемая плотность оболочки (Task 6) ---

    @Test
    fun satelliteRadiusScalesWithCustomOrbitShellBase() {
        val base = 2.0
        val leo = satelliteOrbitRadiusFromPeriod(0.06, base)
        val geo = satelliteOrbitRadiusFromPeriod(1.0, base)
        assertEquals(EARTH_RADIUS * base * ORBIT_SHELL_K_MIN, leo, 1e-9)
        assertEquals(EARTH_RADIUS * base * ORBIT_SHELL_K_GEO, geo, 1e-9)
    }

    @Test
    fun orbitSpecScalesWithCustomOrbitShellBase() {
        val base = 2.5
        val iss = sampleSpaceObject(id = "iss", name = "МКС")
        val spec = satelliteOrbitSpecFor(iss, base)
        val low = EARTH_RADIUS * base * ORBIT_SHELL_K_MIN
        val high = EARTH_RADIUS * base * ORBIT_SHELL_K_MAX
        assertTrue(spec.radius in low..high)
    }

    // --- «величина» спутника и затухание при отдалении (Task 7) ---
    // В API нет поля magnitude/размера, поэтому «величина» выводится детерминированно
    // из id (satelliteSizeFactor ∈ [0.4, 1.0)): более крупные — ярче, мелкие — тусклее.

    @Test
    fun satelliteSizeFactorIsDeterministicAndInRange() {
        val a = satelliteSizeFactor("iss")
        val b = satelliteSizeFactor("iss")
        val c = satelliteSizeFactor("geo-1")
        assertTrue(a in 0.4..1.0)
        assertEquals(a, b)
        assertNotEquals(a, c)
    }

    @Test
    fun satelliteDistanceFadeFadesNearSatellitesBeforeFarOnes() {
        val base = ORBIT_SHELL_BASE
        val nearRadius = EARTH_RADIUS * base * ORBIT_SHELL_K_MIN
        val farRadius = EARTH_RADIUS * base * ORBIT_SHELL_K_GEO
        // Вблизи (большой зум) все спутники полностью ярки.
        assertEquals(1.0, satelliteDistanceFade(40.0, nearRadius, base), 1e-9)
        assertEquals(1.0, satelliteDistanceFade(40.0, farRadius, base), 1e-9)
        // При отдалении ближние (LEO) тускнеют раньше дальних (GEO).
        assertTrue(satelliteDistanceFade(1.0, nearRadius, base) < satelliteDistanceFade(1.0, farRadius, base))
        // На максимальном отдалении всё погашено.
        assertEquals(0.0, satelliteDistanceFade(0.2, nearRadius, base), 1e-9)
        assertEquals(0.0, satelliteDistanceFade(0.2, farRadius, base), 1e-9)
    }

    @Test
    fun satelliteBrightnessIsSizeFactorScaledByDistanceFade() {
        val base = ORBIT_SHELL_BASE
        val nearRadius = EARTH_RADIUS * base * ORBIT_SHELL_K_MIN
        val id = "iss"
        // Вблизи fade = 1, поэтому яркость равна фактору размера.
        assertEquals(satelliteSizeFactor(id), satelliteBrightness(40.0, nearRadius, id, base), 1e-9)
        // В общем случае яркость = расстояние-фейд × размер.
        assertEquals(
            satelliteDistanceFade(1.0, nearRadius, base) * satelliteSizeFactor(id),
            satelliteBrightness(1.0, nearRadius, id, base),
            1e-9,
        )
    }

    @Test
    fun largerSatelliteIsBrighterAtSameDistance() {
        // «Величина» — синтетический размер по хэшу id: при одинаковом расстоянии
        // спутник с большим sizeFactor обязан быть ярче (зависимость плавная).
        val base = ORBIT_SHELL_BASE
        val radius = EARTH_RADIUS * base * ORBIT_SHELL_K_MIN
        val zoom = 1.0
        val big = "sat-big"
        val small = "sat-small"
        val bf = satelliteSizeFactor(big)
        val sf = satelliteSizeFactor(small)
        if (bf == sf) return // коллизия хэша — тест нерепрезентативен
        val brightBig = satelliteBrightness(zoom, radius, big, base)
        val brightSmall = satelliteBrightness(zoom, radius, small, base)
        assertEquals(bf > sf, brightBig > brightSmall)
    }

    // --- earthWorld / objectWorldPosition ---

    @Test
    fun earthWorldReturnsEarthFromFallback() {
        val e = earthWorld(emptyList(), 0.0)
        assertTrue(e.length() > 0.1) // Земля на ~1 а.е. от Солнца, не в центре
        assertEquals(e, earthWorld(emptyList(), 0.0))
    }

    @Test
    fun earthWorldPrefersCatalogEarthOverFallback() {
        val earth = sampleSpaceObject(
            id = "earth",
            name = "Земля",
            category = ObjectCategory.PLANET,
            sourceId = "HORIZONS:399",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 100.0),
        )
        val withCatalog = earthWorld(listOf(earth), 0.0)
        val withoutCatalog = earthWorld(emptyList(), 0.0)
        assertTrue(withCatalog != withoutCatalog)
    }

    @Test
    fun objectWorldPositionForSatelliteMatchesSpecAndEarth() {
        val iss = sampleSpaceObject(
            id = "iss",
            name = "МКС",
            orbitalElements = ModelOrbitalElements(semiMajorAxisAu = 1.0, periodDays = 0.06),
        )
        val days = 3.0
        val expected = satellitePoint3(satelliteOrbitSpecFor(iss), days, earthWorld(emptyList(), days))
        assertEquals(expected, objectWorldPosition(iss, emptyList(), days))
    }

    @Test
    fun objectWorldPositionForSolarBodyUsesReferenceOrbit() {
        val earth = sampleSpaceObject(
            id = "earth",
            name = "Земля",
            category = ObjectCategory.PLANET,
            sourceId = "HORIZONS:399",
        )
        val expected = solarBodyWorld3(0.0, SOLAR_BODIES.first { it.name == "Земля" }.orbit!!)
        assertEquals(expected, objectWorldPosition(earth, emptyList(), 0.0))
    }
}
