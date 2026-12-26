package com.artemwhite.client.core.domain.spacemap

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.OrbitalElements as ModelOrbitalElements
import com.artemwhite.client.core.domain.model.SpaceObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite.spaceObjectType

/**
 * Чистая (без Compose) математика псевдо-3D карты: орбитальные элементы тел
 * Солнечной системы, их позиции в 3D-мире, детерминированные позиции
 * звёзд/туманностей/галактик для глубокого поля, камера (поворот + зум) и сбор
 * маркеров для отрисовки и hit-test'а. Всё в нормализованных координатах, чтобы
 * Canvas масштабировал под свой размер.
 */

/** Элементы орбиты тела (для схематичной, не в масштабе карты). Не-null рабочие значения. */
data class OrbitalElements(
    val semiMajorAxisAu: Double,
    val periodDays: Double,
    val eccentricity: Double,
    val inclinationDeg: Double,
    val nodeDeg: Double,
    val meanAnomalyDeg: Double,
)

/**
 * Переводит сериализуемые элементы из бэкенда в рабочие. Требует большую полуось
 * и период (без них нет движения); остальные углы опциональны. null — элементов нет.
 */
fun ModelOrbitalElements.toMath(): OrbitalElements? {
    val a = semiMajorAxisAu?.takeIf { it > 0.0 } ?: return null
    val p = periodDays?.takeIf { it > 0.0 } ?: return null
    return OrbitalElements(
        semiMajorAxisAu = a,
        periodDays = p,
        eccentricity = eccentricity ?: 0.0,
        inclinationDeg = inclinationDeg ?: 0.0,
        nodeDeg = nodeDeg ?: 0.0,
        meanAnomalyDeg = meanAnomalyDeg ?: 0.0,
    )
}

/** Эталонное тело Солнечной системы. `orbit == null` — тело в центре (Солнце). */
data class SolarBody(
    val sourceId: String,
    val name: String,
    val orbit: OrbitalElements?,
)

/** Крупнейшая большая полуось (Нептун) — нормировочная константа радиальной шкалы. */
const val A_MAX = 30.07

/** Отступ, чтобы внешняя орбита не упиралась в край холста. */
private const val RADIAL_MARGIN = 0.88

/**
 * Показатель степени радиальной шкалы. Прежний sqrt (0.5) слишком сжимал внешние
 * орбиты — соседние кольца Юпитера–Нептуна почти сливались; 1.0 (линейно) разводит
 * внешние кольца, но схлопывает внутренние. 0.75 — компромисс: кольца внешних планет
 * заметно разъезжаются, внутренние остаются читаемыми.
 */
private const val RADIAL_EXPONENT = 0.75

/** Минимальная доля радиуса самой внутренней орбиты — чтобы Меркурий не схлопывался
 *  к Солнцу при поднятии экспоненты к линейному виду. */
private const val MIN_RING_FRACTION = 0.10

/** Радиусы маркеров в нормализованных единицах. */
const val SUN_RADIUS = 0.050
const val PLANET_RADIUS = 0.018
const val SATELLITE_RADIUS = 0.011
const val DEEP_RADIUS = 0.009

/** Стилизованный радиус Земли для орбитальной оболочки спутников (норм. единицы).
 *  Совпадает с [PLANET_RADIUS]: оболочка читается как орбиты вокруг «планеты-Земли».
 *  Меньше [MOON_RING], чтобы даже GEO-спутники крутились ближе Земли, чем Луна. */
const val EARTH_RADIUS = PLANET_RADIUS

/** Базовый множитель оболочки: R_orbit = [ORBIT_SHELL_BASE] × R_earth × k. Спутники
 *  крутятся почти вплотную к поверхности (LEO ≈ +0.3 R_earth), а не на удалённом
 *  диаметре — иначе между Землёй и её орбитальной оболочкой зияет зазор в целую Землю. */
const val ORBIT_SHELL_BASE = 1.3

/** Валидный диапазон настройки плотности орбит (слайдер UI локальной карты). */
const val ORBIT_SHELL_BASE_MIN = 1.0
const val ORBIT_SHELL_BASE_MAX = 3.0

/** Диапазон k для низких/средних орбит: 1.00 (LEO) … 1.15 (высокая). */
const val ORBIT_SHELL_K_MIN = 1.00
const val ORBIT_SHELL_K_MAX = 1.15

/** GEO-спутники могут уходить максимум до k = 1.20. */
const val ORBIT_SHELL_K_GEO = 1.20

/** Максимальный радиус оболочки спутников (для волны проявления). */
const val ORBIT_SHELL_MAX_RADIUS = EARTH_RADIUS * ORBIT_SHELL_BASE * ORBIT_SHELL_K_GEO

/** Максимальный радиус оболочки спутников для заданной плотности [orbitShellBase]. */
fun satelliteOrbitMaxRadius(orbitShellBase: Double): Double =
    EARTH_RADIUS * orbitShellBase * ORBIT_SHELL_K_GEO

/** Период типичной LEO-орбиты (МКС ~92 мин ≈ 0.064 сут) — нижняя граница шкалы k. */
private const val LEO_PERIOD_DAYS = 0.06

/** Период GEO-орбиты (~0.997 сут) — верхняя граница шкалы k (дальше — плато). */
private const val GEO_PERIOD_DAYS = 1.0

/** Fallback-радиус орбиты спутника без надёжного периода (k ≈ 1.07). */
const val SATELLITE_RING = EARTH_RADIUS * ORBIT_SHELL_BASE * 1.07

/** Максимальный визуальный радиус орбиты спутника (совпадает с [ORBIT_SHELL_MAX_RADIUS]). */
const val SATELLITE_RING_MAX = ORBIT_SHELL_MAX_RADIUS

/** Визуальный радиус орбиты луны вокруг планеты (в нормированных единицах). */
const val MOON_RING = 0.045

/** Период обращения спутника по умолчанию (суток): реальные низкие орбиты (у МКС ~92 мин)
 *  при скорости времени 1 дн/с сливались бы в кольцо, поэтому наглядный минимум — одни сутки. */
private const val DEFAULT_SATELLITE_PERIOD_DAYS = 1.0

/** Радиус «пояса» астероидов/комет (между орбитами Марса и Юпитера, ~2.6 а.е.). */
private const val BELT_RADIUS = 0.26

/** Эталонные тела Солнечной системы (источники — JPL Horizons, совпадают с сид-миграцией). */
val SOLAR_BODIES: List<SolarBody> = listOf(
    SolarBody("HORIZONS:10", "Солнце", null),
    SolarBody("HORIZONS:199", "Меркурий", OrbitalElements(0.387, 87.97, 0.206, 7.00, 48.33, 174.8)),
    SolarBody("HORIZONS:299", "Венера", OrbitalElements(0.723, 224.70, 0.007, 3.39, 76.68, 50.1)),
    SolarBody("HORIZONS:399", "Земля", OrbitalElements(1.000, 365.25, 0.017, 0.00, 0.00, 100.0)),
    SolarBody("HORIZONS:499", "Марс", OrbitalElements(1.524, 686.98, 0.093, 1.85, 49.56, 19.4)),
    SolarBody("HORIZONS:599", "Юпитер", OrbitalElements(5.203, 4332.59, 0.048, 1.30, 100.5, 20.0)),
    SolarBody("HORIZONS:699", "Сатурн", OrbitalElements(9.537, 10759.2, 0.054, 2.49, 113.7, 320.0)),
    SolarBody("HORIZONS:799", "Уран", OrbitalElements(19.191, 30688.5, 0.047, 0.77, 74.0, 142.0)),
    SolarBody("HORIZONS:899", "Нептун", OrbitalElements(30.070, 60182.0, 0.009, 1.77, 131.8, 256.0)),
)

/** Находит эталонное тело по объекту каталога (по source_id или имени). */
fun solarBodyFor(obj: SpaceObject): SolarBody? =
    SOLAR_BODIES.firstOrNull { it.sourceId == obj.sourceId || it.name == obj.name }

// --- Time-warp: реальное время → 24 сут/с ---

/** Реальное время: 1 модельный день за 1 реальный день. */
const val REAL_TIME_DAYS_PER_SECOND = 1.0 / 86400.0

/** Верхняя граница скорости (24 суток за секунду реального времени). */
const val MAX_DAYS_PER_SECOND = 24.0

/** Логарифмический слайдер [0..1] → скорость в днях за секунду. */
fun daysPerSecondFromSlider(t: Double): Double =
    REAL_TIME_DAYS_PER_SECOND * (MAX_DAYS_PER_SECOND / REAL_TIME_DAYS_PER_SECOND).pow(t.coerceIn(0.0, 1.0))

/** Скорость в днях за секунду → позиция логарифмического слайдера [0..1]. */
fun sliderFromDaysPerSecond(daysPerSecond: Double): Double {
    val ratio = (daysPerSecond / REAL_TIME_DAYS_PER_SECOND).coerceAtLeast(1.0)
    return (ln(ratio) / ln(MAX_DAYS_PER_SECOND / REAL_TIME_DAYS_PER_SECOND)).coerceIn(0.0, 1.0)
}

/** Мировая позиция объекта каталога по его орбитальным элементам (или эталону). */
fun solarObjectWorld(obj: SpaceObject, days: Double): Vec3 {
    val orbit = obj.orbitalElements?.toMath() ?: solarBodyFor(obj)?.orbit
    return orbit?.let { solarBodyWorld3(days, it) } ?: Vec3(0.0, 0.0, 0.0)
}

/** Текущая средняя аномалия (радианы) на момент `days` от эпохи. */
fun meanAnomalyRad(days: Double, orbit: OrbitalElements): Double {
    if (orbit.periodDays <= 0.0) return 0.0
    val deg = (orbit.meanAnomalyDeg + 360.0 * (days / orbit.periodDays)) % 360.0
    return deg * PI / 180.0
}

/**
 * Гелиоцентрическая позиция (x, y, z в а.е.) на момент `days`. Упрощённая
 * эллиптическая орбита: r = a(1 - e·cos M), угол = M; наклон даёт вертикальную
 * составляющую. Для Солнца (period == 0) возвращает (0, 0, 0).
 */
fun heliocentricPosition(days: Double, orbit: OrbitalElements): Triple<Double, Double, Double> {
    if (orbit.periodDays <= 0.0 || orbit.semiMajorAxisAu <= 0.0) return Triple(0.0, 0.0, 0.0)
    val m = meanAnomalyRad(days, orbit)
    val e = orbit.eccentricity
    val a = orbit.semiMajorAxisAu
    val r = a * (1.0 - e * cos(m))
    val x = r * cos(m)
    val y = r * sin(m)
    val z = a * sin(orbit.inclinationDeg * PI / 180.0) * sin(m + orbit.nodeDeg * PI / 180.0)
    return Triple(x, y, z)
}

/**
 * Радиальная шкала отображения: большая полуось (а.е.) → нормированный радиус.
 *
 * Прежняя sqrt-шкала (`(a/A_MAX)^0.5`) слишком сжимала внешние орбиты, и соседние
 * кольца планет почти сливались. Чтобы кольца были заметно дальше друг от друга,
 * экспонента поднята ближе к линейному отображению (0.5 → [RADIAL_EXPONENT]) и добавлен
 * минимальный зазор [MIN_RING_FRACTION], не дающий внутренним орбитам схлопнуться к
 * Солнцу. Нептун (a = [A_MAX]) остаётся ровно на [RADIAL_MARGIN], поэтому вся система
 * по-прежнему помещается в обзор при зуме по умолчанию:
 *
 *   u = (a / A_MAX) ^ RADIAL_EXPONENT
 *   t = MIN_RING_FRACTION + (1 - MIN_RING_FRACTION) * u
 *   radius = t * RADIAL_MARGIN
 */
fun radialScale(semiMajorAxisAu: Double): Double {
    if (semiMajorAxisAu <= 0.0) return 0.0
    val u = (semiMajorAxisAu / A_MAX).pow(RADIAL_EXPONENT)
    val t = MIN_RING_FRACTION + (1.0 - MIN_RING_FRACTION) * u
    return t * RADIAL_MARGIN
}

// --- 3D-мир и камера ---

/** Точка в 3D-мире (нормированные координаты, эклиптика в плоскости x-y). */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3): Vec3 = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3): Vec3 = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double): Vec3 = Vec3(x * s, y * s, z * s)
    fun length(): Double = sqrt(x * x + y * y + z * z)
}

/**
 * Камера: поворот (yaw — азимут вокруг вертикальной оси, pitch — наклон эклиптики),
 * непрерывный зум [zoom] (1.0 — обзор всей системы, >1 — приближение, <1 — отдаление)
 * и фокальная точка [center] (для «открытия системы» планеты).
 */
data class Camera(
    val yaw: Double = 0.0,
    val pitch: Double = 0.5,
    val zoom: Double = 1.0,
    val center: Vec3 = Vec3(0.0, 0.0, 0.0),
)

/** Поворачивает точку вокруг осей Z (yaw) и X (pitch). */
fun Vec3.rotate(yaw: Double, pitch: Double): Vec3 {
    val cy = cos(yaw)
    val sy = sin(yaw)
    val x1 = x * cy - y * sy
    val y1 = x * sy + y * cy
    val cp = cos(pitch)
    val sp = sin(pitch)
    val y2 = y1 * cp - z * sp
    val z2 = y1 * sp + z * cp
    return Vec3(x1, y2, z2)
}

/** Нормализованная точка на экране с глубиной (-1..1). */
data class NormPoint(val x: Double, val y: Double, val depth: Double)

/** Проецирует мировую точку на экран через камеру (поворот + центрирование + зум). */
fun project(world: Vec3, camera: Camera): NormPoint {
    val p = (world - camera.center).rotate(camera.yaw, camera.pitch)
    return NormPoint(x = p.x * camera.zoom, y = p.y * camera.zoom, depth = p.z)
}

/** Уровень LOD (0 — Солнечная система, 1 — Галактика, 2 — Вселенная) по зуму. */
fun levelForZoom(zoom: Double): Double = (1.0 / zoom - 1.0).coerceIn(0.0, 2.0)

/**
 * Нормализованная 3D-позиция тела на гелиоцентрической орбите (эклиптика в x-y,
 * наклон даёт z). Солнце (orbit == null) — в центре.
 */
fun solarBodyWorld3(days: Double, orbit: OrbitalElements): Vec3 {
    val m = meanAnomalyRad(days, orbit)
    val r = radialScale(orbit.semiMajorAxisAu)
    val z = r * sin(orbit.inclinationDeg * PI / 180.0) * sin(m + orbit.nodeDeg * PI / 180.0)
    return Vec3(r * cos(m), r * sin(m), z)
}

/** Позиция луны — планетоцентрическая орбита малого визуального радиуса вокруг родителя. */
fun moonPoint3(days: Double, moonOrbit: OrbitalElements, parent: Vec3): Vec3 {
    val m = meanAnomalyRad(days, moonOrbit)
    return parent + Vec3(MOON_RING * cos(m), MOON_RING * sin(m), 0.0)
}

/** Точки каркасного кольца луны вокруг [center] радиуса [radius] (для отрисовки через drawRing). */
fun moonRingPath(center: Vec3, radius: Double, segments: Int = 32): List<Vec3> =
    (0 until segments).map { i ->
        val m = 2.0 * PI * i / segments
        Vec3(center.x + radius * cos(m), center.y + radius * sin(m), center.z)
    }

/**
 * Мировая траектория орбиты тела (для отрисовки каркасной окружности). Игнорирует
 * эксцентриситет (схематичная карта) — круг радиуса [radialScale] в плоскости эклиптики,
 * наклонённый на [OrbitalElements.inclinationDeg].
 */
fun orbitPathWorld3(orbit: OrbitalElements, segments: Int = 72): List<Vec3> {
    val r = radialScale(orbit.semiMajorAxisAu)
    if (r <= 0.0) return emptyList()
    val inc = orbit.inclinationDeg * PI / 180.0
    val node = orbit.nodeDeg * PI / 180.0
    return (0 until segments).map { i ->
        val m = 2.0 * PI * i / segments
        Vec3(r * cos(m), r * sin(m), r * sin(inc) * sin(m + node))
    }
}

/**
 * Визуальный радиус орбиты спутника вокруг Земли по периоду обращения (сутки).
 *
 * Масштаб стилизованный (не физический): все спутники живут в тонкой оболочке
 * R_orbit = [ORBIT_SHELL_BASE] × R_earth × k, где k растёт от [ORBIT_SHELL_K_MIN]
 * (низкая LEO) до [ORBIT_SHELL_K_GEO] (GEO). Период — надёжный сигнал высоты орбиты (полуось у
 * спутников может прийти в километрах, поэтому её шкалу не используем). null /
 * неположительный период — fallback [SATELLITE_RING].
 */
fun satelliteOrbitRadiusFromPeriod(periodDays: Double?, orbitShellBase: Double = ORBIT_SHELL_BASE): Double {
    if (periodDays == null || periodDays <= 0.0) return EARTH_RADIUS * orbitShellBase * 1.07
    val t = ((periodDays - LEO_PERIOD_DAYS) / (GEO_PERIOD_DAYS - LEO_PERIOD_DAYS)).coerceIn(0.0, 1.0)
    val k = ORBIT_SHELL_K_MIN + (ORBIT_SHELL_K_GEO - ORBIT_SHELL_K_MIN) * t
    return EARTH_RADIUS * orbitShellBase * k
}

/**
 * Орбита спутника Земли для отрисовки: радиус (стилизованная оболочка), наклонение/узел/
 * эксцентриситет (реальные — из орбитальных элементов, или детерминированные — для
 * процедурных), фаза, период и признак «оценка» (SIM, нет данных).
 */
data class SatelliteOrbitSpec(
    val radius: Double,
    val inclinationDeg: Double,
    val nodeDeg: Double,
    val eccentricity: Double,
    val phaseRad: Double,
    val periodDays: Double,
    val simulated: Boolean,
)

/**
 * Орбита спутника: если в каталоге есть орбитальные элементы — строим по ним (период
 * задаёт радиус оболочки, наклонение/узел/эксцентриситет — форму), иначе — процедурная
 * детерминированная орбита (seed = id объекта).
 *
 * Допущение: бэкенд CelesTrak отдаёт только период (из mean motion TLE) и полуось;
 * наклонение/узел/эксцентриситет в API отсутствуют. Поэтому, если эти углы не заданы,
 * плоскость и форма орбиты выводятся детерминированно по типу спутника и его id — так
 * орбиты не сливаются в один экваториальный диаметр, оставаясь стабильными между кадрами.
 */
fun satelliteOrbitSpecFor(obj: SpaceObject, orbitShellBase: Double = ORBIT_SHELL_BASE): SatelliteOrbitSpec {
    val el = obj.orbitalElements?.toMath()
    if (el != null) {
        return SatelliteOrbitSpec(
            radius = satelliteOrbitRadiusFromPeriod(el.periodDays, orbitShellBase),
            inclinationDeg = obj.orbitalElements.inclinationDeg ?: deterministicInclinationDeg(obj),
            nodeDeg = obj.orbitalElements.nodeDeg ?: hash01("${obj.id}:node") * 360.0,
            eccentricity = (obj.orbitalElements.eccentricity ?: hash01("${obj.id}:ecc") * 0.06).coerceIn(0.0, 0.6),
            phaseRad = deterministicAngle(obj.id),
            periodDays = el.periodDays.takeIf { it >= DEFAULT_SATELLITE_PERIOD_DAYS } ?: DEFAULT_SATELLITE_PERIOD_DAYS,
            simulated = false,
        )
    }
    val kMax = if (obj.spaceObjectType() == SpaceObjectType.GEO) ORBIT_SHELL_K_GEO else ORBIT_SHELL_K_MAX
    val k = ORBIT_SHELL_K_MIN + (kMax - ORBIT_SHELL_K_MIN) * hash01("${obj.id}:alt")
    return SatelliteOrbitSpec(
        radius = EARTH_RADIUS * orbitShellBase * k,
        inclinationDeg = hash01("${obj.id}:inc") * 40.0,
        nodeDeg = hash01("${obj.id}:node") * 360.0,
        eccentricity = hash01("${obj.id}:ecc") * 0.06,
        phaseRad = deterministicAngle(obj.id),
        periodDays = DEFAULT_SATELLITE_PERIOD_DAYS,
        simulated = true,
    )
}

/** Детерминированный наклон орбиты для спутника без реальных элементов: физически
 *  правдоподобное базовое значение по типу + разброс по id, чтобы орбиты одного типа
 *  не сливались в одну плоскость. */
private fun deterministicInclinationDeg(obj: SpaceObject): Double {
    val base = when (obj.spaceObjectType()) {
        SpaceObjectType.GEO -> 45.0     // GEO без реального наклонения: разносим в объёмный
                                        // пояс (а не один экваториальный тор), чтобы читались
                                        // отдельные плоскости GEO-спутников
        SpaceObjectType.GNSS -> 55.0    // GPS/ГЛОНАСС/Galileo/BeiDou — ~55°
        SpaceObjectType.STATION -> 51.6 // МКС — 51.6°
        SpaceObjectType.WEATHER -> 98.0 // полярные/солнечно-синхронные
        SpaceObjectType.STARLINK -> 53.0
        SpaceObjectType.ONEWEB -> 87.9
        else -> 45.0
    }
    return (base + (hash01("${obj.id}:inc") - 0.5) * 20.0).coerceIn(0.0, 180.0)
}

/** Позиция спутника Земли — по [SatelliteOrbitSpec]. Наклонение и восходящий узел (RAAN)
 *  поворачивают орбитальную плоскость, поэтому при разбросе inc/node орбиты образуют
 *  сферическую оболочку, а не сливаются в экваториальный тор. */
fun satellitePoint3(spec: SatelliteOrbitSpec, days: Double, earth: Vec3): Vec3 {
    val m = spec.phaseRad + 2.0 * PI * (days / spec.periodDays)
    val r = spec.radius * (1.0 - spec.eccentricity * cos(m))
    val inc = spec.inclinationDeg * PI / 180.0
    val node = spec.nodeDeg * PI / 180.0
    val cosM = cos(m)
    val sinM = sin(m)
    val cosInc = cos(inc)
    val sinInc = sin(inc)
    val cosNode = cos(node)
    val sinNode = sin(node)
    val x = r * (cosM * cosNode - sinM * cosInc * sinNode)
    val y = r * (cosM * sinNode + sinM * cosInc * cosNode)
    val z = r * (sinM * sinInc)
    return earth + Vec3(x, y, z)
}

/** Траектория орбиты спутника вокруг Земли (каркасное кольцо), повёрнутая наклонением и RAAN. */
fun satelliteOrbitPath3(spec: SatelliteOrbitSpec, earth: Vec3, segments: Int = 48): List<Vec3> {
    val inc = spec.inclinationDeg * PI / 180.0
    val node = spec.nodeDeg * PI / 180.0
    val cosInc = cos(inc)
    val sinInc = sin(inc)
    val cosNode = cos(node)
    val sinNode = sin(node)
    return (0 until segments).map { i ->
        val m = 2.0 * PI * i / segments
        val r = spec.radius * (1.0 - spec.eccentricity * cos(m))
        val cosM = cos(m)
        val sinM = sin(m)
        Vec3(
            earth.x + r * (cosM * cosNode - sinM * cosInc * sinNode),
            earth.y + r * (cosM * sinNode + sinM * cosInc * cosNode),
            earth.z + r * (sinM * sinInc),
        )
    }
}

/**
 * Волна проявления спутников локальной карты: фронт идёт от Земли наружу, спутники ближе
 * к планете проявляются раньше. `t` в [0..1] — прогресс волны, `r` — радиус орбиты.
 */
fun revealWave(r: Double, t: Double, orbitShellBase: Double = ORBIT_SHELL_BASE): Double {
    val maxRadius = satelliteOrbitMaxRadius(orbitShellBase)
    val front = t * maxRadius
    val width = 0.18 * maxRadius
    return ((front - r) / width + 1.0).coerceIn(0.0, 1.0)
}

/** «Дистанция» камеры (1/zoom), с которой начинают гаснуть ближние (LEO) спутники. */
private const val SATELLITE_FADE_START_NEAR = 0.5

/** Насколько позже (по «дистанции») гаснут дальние (GEO) спутники относительно ближних. */
private const val SATELLITE_FADE_START_SPAN = 1.5

/** Ширина плавного перехода затухания (в «дистанции» камеры). */
private const val SATELLITE_FADE_RANGE = 1.0

/**
 * Детерминированная «величина» (размер) спутника [0.4..1.0]. В API нет ни размера, ни
 * звёздной величины, поэтому выводится из id (стабильно между кадрами). Допущение: размер
 * синтетический; больше — ярче, меньше — тусклее (монотонно, без ступеней).
 */
fun satelliteSizeFactor(id: String): Double = 0.4 + 0.6 * hash01("$id:size")

/**
 * Множитель затухания спутника при отдалении камеры. Дистанция d = 1/zoom (в этой
 * ортографической проекции зум обратно пропорционален дистанции до сцены). Порог затухания
 * растёт с радиусом орбиты, поэтому «дальние» (высокие) орбиты гаснут позже и при отдалении
 * остаются видимыми, тогда как прижатые к Земле гаснут первыми. Плавный lerp без ступеней.
 */
fun satelliteDistanceFade(zoom: Double, orbitRadius: Double, orbitShellBase: Double = ORBIT_SHELL_BASE): Double {
    val d = 1.0 / zoom
    val nearRadius = EARTH_RADIUS * orbitShellBase * ORBIT_SHELL_K_MIN
    val maxRadius = satelliteOrbitMaxRadius(orbitShellBase)
    val t = if (maxRadius > nearRadius) ((orbitRadius - nearRadius) / (maxRadius - nearRadius)).coerceIn(0.0, 1.0) else 0.0
    val start = SATELLITE_FADE_START_NEAR + SATELLITE_FADE_START_SPAN * t
    return (1.0 - (d - start) / SATELLITE_FADE_RANGE).coerceIn(0.0, 1.0)
}

/** Итоговая яркость спутника: затухание при отдалении × «величина» (размер). */
fun satelliteBrightness(zoom: Double, orbitRadius: Double, id: String, orbitShellBase: Double = ORBIT_SHELL_BASE): Double =
    satelliteDistanceFade(zoom, orbitRadius, orbitShellBase) * satelliteSizeFactor(id)

/** Позиция астероида/кометы без орбитальных данных — детерминированная точка «пояса». */
fun beltWorldPoint(name: String, days: Double): Vec3 {
    val theta = deterministicAngle(name) + days * 0.02
    return Vec3(BELT_RADIUS * cos(theta), BELT_RADIUS * sin(theta), 0.0)
}

/** Детерминированный 32-битный FNV-1a хеш строки. */
private fun hash32(s: String): Int {
    var h = 0x811c9dc5.toInt()
    for (b in s.encodeToByteArray()) {
        h = h xor b.toInt()
        h *= 16777619
    }
    return h
}

/** Детерминированное число [0, 1) по строке. */
private fun hash01(s: String): Double = hash32(s).toUInt().toDouble() / 4294967295.0

/**
 * Входит ли «массовый» объект в отображаемую долю своего типа [fractions] (0..1).
 * Доля считается детерминированно по id, поэтому набор видимых объектов стабилен
 * между кадрами (не мерцает), а фокусный объект показывается всегда. Типы без
 * записи в карте показываются полностью (1.0).
 */
internal fun includedByFraction(obj: SpaceObject, fractions: Map<MarkerKind, Double>, focusObjectId: String?): Boolean {
    if (obj.id == focusObjectId) return true
    val fraction = fractions[kindFor(obj.category)] ?: 1.0
    if (fraction >= 1.0) return true
    return hash01(obj.id) < fraction
}

/** Детерминированный угол (радианы) по имени. */
fun deterministicAngle(name: String): Double = 2.0 * PI * hash01(name)

/** Детерминированный единичный вектор направления на сфере по имени. */
fun deterministicUnitVector(name: String): Triple<Double, Double, Double> {
    val r1 = hash01(name)
    val r2 = hash01(name + "#")
    val theta = acos((2.0 * r1 - 1.0).coerceIn(-1.0, 1.0))
    val phi = 2.0 * PI * r2
    val st = sin(theta)
    return Triple(st * cos(phi), st * sin(phi), cos(theta))
}

/**
 * Нормализованная 3D-позиция объекта глубокого поля (звёзды/туманности/галактики).
 * `zScale` сплющивает распределение в диск (галактика) или оставляет сферой (вселенная).
 */
fun deepFieldWorldPoint(name: String, zScale: Double): Vec3 {
    val (ux, uy, uz) = deterministicUnitVector(name)
    val v = Vec3(ux, uy, uz * zScale)
    val n = v.length().coerceAtLeast(1e-6)
    return v * (1.0 / n)
}

/** Детерминированный радиус объекта глубокого поля (разброс, чтобы тела не сливались). */
private fun deepFieldRadius(name: String): Double {
    val (_, _, z) = deterministicUnitVector("$name#radius")
    return 0.7 + 0.9 * (0.5 + 0.5 * z)
}

/** Тип маркера — определяет, к какому слою масштаба он относится. */
enum class MarkerKind { SUN, PLANET, MOON, SATELLITE, ASTEROID, COMET, STAR, EXOPLANET, NEBULA, GALAXY }

/** Маркер для отрисовки и hit-test'а. */
data class Marker(
    val objectId: String?,
    val label: String,
    val x: Double,
    val y: Double,
    val depth: Double,
    val category: ObjectCategory,
    val kind: MarkerKind,
    val radius: Double,
    val alpha: Double,
    val spaceType: SpaceObjectType? = null,
    val reveal: Double = 1.0,
    val brightness: Double = 1.0,
)

/**
 * Индекс каталога для O(1)-поиска объектов по id и по (sourceId | name). Строится один
 * раз на список объектов и устраняет O(n²)-сканы (`firstOrNull` по списку в цикле) в
 * hot path: маркеры, траектории, фильтр по статусу, родительские планеты лун.
 */
data class SpaceObjectIndex(
    val byId: Map<String, SpaceObject>,
    val bySourceOrName: Map<String, SpaceObject>,
) {
    companion object {
        fun of(objects: List<SpaceObject>): SpaceObjectIndex {
            val byId = HashMap<String, SpaceObject>(objects.size)
            val bySourceOrName = HashMap<String, SpaceObject>(objects.size * 2)
            for (o in objects) {
                byId[o.id] = o
                bySourceOrName[o.sourceId] = o
                bySourceOrName[o.name] = o
            }
            return SpaceObjectIndex(byId, bySourceOrName)
        }
    }
}

/** Размер ячейки экранного грида (в пикселях): не меньше 64 px и масштабируется с холстом,
 *  чтобы число ячеек оставалось умеренным на любом экране. */
fun gridCellSize(width: Float, height: Float): Float = maxOf(64.0f, minOf(width, height) / 12.0f)

/**
 * Экранный грид маркеров: спроецированные маркеры раскладываются по квадратным ячейкам
 * [cellSize] пикселей. Позволяет (а) отсекать целые ячейки вне холста при отрисовке и
 * (б) проверять в hit-test'е только соседние с тапом ячейки — вместо линейного скана
 * всех маркеров. Перестраивается каждый кадр: детерминированно и дёшево.
 */
class ScreenGrid(private val cellSize: Float) {
    private val cells = HashMap<Long, MutableList<Marker>>()

    /** Ключ ячейки (col, row) → одно 64-битное число (старшие 32 бита — col, младшие — row). */
    private fun key(col: Int, row: Int): Long = (col.toLong() shl 32) or (row.toLong() and 0xFFFFFFFFL)

    private fun col(px: Float): Int = floor(px / cellSize).toInt()
    private fun row(py: Float): Int = floor(py / cellSize).toInt()

    fun insert(px: Float, py: Float, marker: Marker) {
        cells.getOrPut(key(col(px), row(py))) { mutableListOf() }.add(marker)
    }

    /** Маркеры в ячейках, пересекающих прямоугольник [minPx..maxPx]×[minPy..maxPy] (отсечение холста). */
    fun markersInBounds(minPx: Float, minPy: Float, maxPx: Float, maxPy: Float): List<Marker> {
        val out = mutableListOf<Marker>()
        for (c in col(minPx)..col(maxPx)) {
            for (r in row(minPy)..row(maxPy)) {
                cells[key(c, r)]?.let { out += it }
            }
        }
        return out
    }

    /** Ячейки (col, row, маркеры), пересекающие прямоугольник — для коллапса плотных кластеров. */
    fun cellsInBounds(minPx: Float, minPy: Float, maxPx: Float, maxPy: Float): List<GridCell> {
        val out = mutableListOf<GridCell>()
        for (c in col(minPx)..col(maxPx)) {
            for (r in row(minPy)..row(maxPy)) {
                cells[key(c, r)]?.let { out.add(GridCell(c, r, it)) }
            }
        }
        return out
    }

    /** Маркеры в ячейках рядом с точкой (небольшая окрестность [cellRadius] ячеек) — для hit-test'а. */
    fun markersNear(px: Float, py: Float, cellRadius: Int = 1): List<Marker> {
        val c = col(px)
        val r = row(py)
        val out = mutableListOf<Marker>()
        for (cc in c - cellRadius..c + cellRadius) {
            for (rr in r - cellRadius..r + cellRadius) {
                cells[key(cc, rr)]?.let { out += it }
            }
        }
        return out
    }
}

/** Ячейка экранного грида: целочисленные координаты (col, row) и маркеры внутри. */
data class GridCell(val col: Int, val row: Int, val markers: List<Marker>)

/** Минимальный радиус попадания по маркеру (пиксели) — мелкие точки остаются
 *  кликабельными на любом зуме и размере окна. */
const val MIN_HIT_RADIUS_PX: Float = 10f

/** Допуск «ничьей» по расстоянию в hit-test'е (пиксели): маркеры, отстоящие друг от друга
 *  не более чем на эту величину, считаются совпавшими по экрану, и тогда побеждает
 *  ближе к камере (больше [Marker.depth]). */
const val HIT_TIE_PX: Float = 2f

/**
 * Выбирает маркер под точкой ([nx], [ny]) в нормализованных экранных координатах
 * (0 в центре холста, 1 на ближней кромке). Радиус попадания = max(radius × 1.5,
 * [MIN_HIT_RADIUS_PX] / [unit]) — не меньше 10 px. Среди попавших побеждает ближайший по
 * экрану; при почти равном расстоянии — ближе к камере (больше depth).
 */
fun nearestHitMarker(candidates: List<Marker>, nx: Double, ny: Double, unit: Float): Marker? {
    if (unit <= 0f) return null
    val minHit = MIN_HIT_RADIUS_PX.toDouble() / unit
    val tieEps = HIT_TIE_PX.toDouble() / unit
    var best: Marker? = null
    var bestDist = Double.MAX_VALUE
    var bestDepth = Double.NEGATIVE_INFINITY
    for (m in candidates) {
        val dx = m.x - nx
        val dy = m.y - ny
        val d = sqrt(dx * dx + dy * dy)
        val hit = max(m.radius * 1.5, minHit)
        if (d >= hit) continue
        // Ближайший маркер; при совпадении по экрану — ближе к камере (depth больше).
        if (d < bestDist - tieEps || (abs(d - bestDist) <= tieEps && m.depth > bestDepth)) {
            best = m
            bestDist = d
            bestDepth = m.depth
        }
    }
    return best
}

/**
 * Прозрачность слоя в зависимости от уровня масштаба (0 = Солнечная система, 1 = Галактика,
 * 2 = Вселенная). Глубокое поле (звёзды/экзопланеты/туманности/галактики) проявляется при
 * отдалении, тела Солнечной системы — при приближении. На «солнечном» масштабе глубокое
 * поле скрыто, чтобы процедурные звёзды не забивали карту планет; на «вселенском» —
 * скрывается Солнечная система.
 */
fun layerAlpha(kind: MarkerKind, level: Float): Double = when (kind) {
    MarkerKind.STAR, MarkerKind.EXOPLANET, MarkerKind.NEBULA, MarkerKind.GALAXY ->
        (level / 2.0).coerceIn(0.0, 1.0)
    else -> (1.0 - level / 2.0).coerceIn(0.0, 1.0)
}

/**
 * Детализация по зуму: луны и спутники проявляются при приближении (zoom > 1) — на
 * общем плане их тесные кольца ([SATELLITE_RING]/[MOON_RING]) сливались бы с родителем.
 * Возвращает множитель прозрачности [0.35..1.0]; прочие типы видны всегда.
 */
fun kindDetail(kind: MarkerKind, zoom: Double): Double = when (kind) {
    MarkerKind.MOON, MarkerKind.SATELLITE ->
        0.35 + 0.65 * ((zoom - 1.0) / 1.0).coerceIn(0.0, 1.0)
    else -> 1.0
}

/** Минимальная итоговая прозрачность маркера по типу: Солнце и планеты не гаснут при
 *  отдалении (кроссфейд слоёв не прячет их целиком), остальные типы могут гаснуть до 0. */
fun minAlphaForKind(kind: MarkerKind): Double = when (kind) {
    MarkerKind.SUN, MarkerKind.PLANET -> 0.6
    else -> 0.0
}

private fun kindFor(category: ObjectCategory): MarkerKind = when (category) {
    ObjectCategory.SATELLITE -> MarkerKind.SATELLITE
    ObjectCategory.MOON -> MarkerKind.MOON
    ObjectCategory.ASTEROID -> MarkerKind.ASTEROID
    ObjectCategory.COMET -> MarkerKind.COMET
    ObjectCategory.STAR -> MarkerKind.STAR
    ObjectCategory.EXOPLANET -> MarkerKind.EXOPLANET
    ObjectCategory.NEBULA -> MarkerKind.NEBULA
    ObjectCategory.GALAXY -> MarkerKind.GALAXY
    ObjectCategory.PLANET -> MarkerKind.PLANET
}

private fun radiusFor(kind: MarkerKind): Double = when (kind) {
    MarkerKind.SUN -> SUN_RADIUS
    MarkerKind.PLANET -> PLANET_RADIUS
    MarkerKind.MOON, MarkerKind.SATELLITE -> SATELLITE_RADIUS
    else -> DEEP_RADIUS
}

/** Позиция объекта каталога (не луны и не эталонные тела) в 3D-мире. */
private fun worldPositionFor(
    obj: SpaceObject,
    days: Double,
    earth: Vec3,
    orbitShellBase: Double = ORBIT_SHELL_BASE,
): Vec3 {
    val orbit = obj.orbitalElements?.toMath()
    return when (obj.category) {
        ObjectCategory.SATELLITE -> satellitePoint3(satelliteOrbitSpecFor(obj, orbitShellBase), days, earth)
        ObjectCategory.ASTEROID, ObjectCategory.COMET ->
            orbit?.let { solarBodyWorld3(days, it) } ?: beltWorldPoint(obj.name, days)
        ObjectCategory.STAR, ObjectCategory.EXOPLANET -> deepFieldWorldPoint(obj.name, 0.30) * deepFieldRadius(obj.name)
        ObjectCategory.NEBULA, ObjectCategory.GALAXY -> deepFieldWorldPoint(obj.name, 1.0) * deepFieldRadius(obj.name)
        ObjectCategory.PLANET ->
            orbit?.let { solarBodyWorld3(days, it) } ?: deepFieldWorldPoint(obj.name, 0.5) * deepFieldRadius(obj.name)
        ObjectCategory.MOON -> Vec3(0.0, 0.0, 0.0)
    }
}

/**
 * Собирает маркеры всех объектов на заданный момент и камеру. Позиции вычисляются в
 * 3D-мире (по орбитальным элементам каталога, с fallback на эталонные [SOLAR_BODIES],
 * «пояс» астероидов и глубокое поле) и проецируются через [camera]. Луны располагаются
 * вокруг своих родительских планет. Фокусный объект всегда остаётся видимым.
 *
 * [objectFractions] — плотность отображения «массовых» объектов по типам
 * (спутники, луны, астероиды, кометы, звёзды, туманности, галактики): для каждого
 * типа показывается детерминированная доля (по хешу id), так что при прокрутке
 * ползунка объекты проявляются/скрываются пропорционально, а Солнце и планеты —
 * всегда. Пустая карта — все типы отображаются полностью (1.0).
 *
 * [showAllSatellites] — `true` (локальная карта Земли) показывает спутники по независимым
 * настройкам типов ([visibleSatelliteIds]) волной проявления [revealWave]
 * ([satelliteRevealT]); `false` (глобальная карта) прячет все спутники и показывает
 * только станции вблизи Земли ([stationReveal]).
 *
 * [orbitShellBase] — настраиваемая плотность оболочки орбит (радиусы пересчитываются без
 * перезагрузки сцены). На локальной карте также задаёт яркость спутников при отдалении
 * ([satelliteBrightness]).
 */
fun buildMarkers(
    objects: List<SpaceObject>,
    days: Double,
    camera: Camera,
    focusObjectId: String? = null,
    objectFractions: Map<MarkerKind, Double> = emptyMap(),
    index: SpaceObjectIndex? = null,
    showAllSatellites: Boolean = false,
    visibleSatelliteIds: Set<String>? = null,
    stationReveal: Double = 1.0,
    satelliteRevealT: Double = 1.0,
    orbitShellBase: Double = ORBIT_SHELL_BASE,
): List<Marker> {
    val idx = index ?: SpaceObjectIndex.of(objects)
    val level = levelForZoom(camera.zoom)
    val world = mutableMapOf<String, Vec3>()
    val matchedIds = mutableSetOf<String>()
    val markers = mutableListOf<Marker>()

    // 1) Солнце и планеты — эталонные тела; при наличии в каталоге — кликабельны.
    // Позиция пишется в `world` всегда (по id каталога или по sourceId эталона),
    // иначе несовпавшие с каталогом тела схлопнулись бы в центр карты.
    for (body in SOLAR_BODIES) {
        val obj = idx.bySourceOrName[body.sourceId] ?: idx.bySourceOrName[body.name]
        if (obj != null) matchedIds.add(obj.id)
        val orbit = obj?.orbitalElements?.toMath() ?: body.orbit
        val p = if (orbit == null) Vec3(0.0, 0.0, 0.0) else solarBodyWorld3(days, orbit)
        val markerId = obj?.id ?: body.sourceId
        world[markerId] = p
        markers.add(
            Marker(
                objectId = markerId,
                label = obj?.name ?: body.name,
                x = 0.0,
                y = 0.0,
                depth = 0.0,
                category = obj?.category ?: if (body.orbit == null) ObjectCategory.STAR else ObjectCategory.PLANET,
                kind = if (body.orbit == null) MarkerKind.SUN else MarkerKind.PLANET,
                radius = if (body.orbit == null) SUN_RADIUS else PLANET_RADIUS,
                alpha = 1.0,
            ),
        )
    }

    // Позиция Земли (для спутников) — из каталога или эталона.
    val earth = earthWorld(objects, days, idx)

    // 2) Остальные объекты каталога (кроме лун — они требуют родителя).
    for (obj in objects) {
        if (obj.id in matchedIds) continue
        if (obj.category == ObjectCategory.MOON) continue
        if (obj.category == ObjectCategory.SATELLITE) {
            // Спутники отбираются по независимым настройкам типа (не общим бюджетом).
            val type = obj.spaceObjectType()
            val orbitRadius = satelliteOrbitRadiusFromPeriod(obj.orbitalElements?.periodDays, orbitShellBase)
            val reveal =
                if (showAllSatellites) {
                    // Локальная карта: волна проявления из оболочки Земли.
                    if (visibleSatelliteIds != null && obj.id !in visibleSatelliteIds) continue
                    revealWave(orbitRadius, satelliteRevealT, orbitShellBase)
                } else {
                    // Глобальная карта: спутники не видны; станции — только вблизи Земли.
                    if (type != SpaceObjectType.STATION) continue
                    stationReveal
                }
            // Яркость по «величине» и затухание при отдалении — только на локальной карте,
            // чтобы не конфликтовать со станционным фейд-ином глобальной карты.
            val brightness =
                if (showAllSatellites) satelliteBrightness(camera.zoom, orbitRadius, obj.id, orbitShellBase)
                else 1.0
            val p = worldPositionFor(obj, days, earth, orbitShellBase)
            world[obj.id] = p
            markers.add(
                Marker(
                    objectId = obj.id,
                    label = obj.name,
                    x = 0.0,
                    y = 0.0,
                    depth = 0.0,
                    category = obj.category,
                    kind = MarkerKind.SATELLITE,
                    radius = SATELLITE_RADIUS,
                    alpha = 1.0,
                    spaceType = type,
                    reveal = reveal,
                    brightness = brightness,
                ),
            )
            continue
        }
        if (!includedByFraction(obj, objectFractions, focusObjectId)) continue
        val p = worldPositionFor(obj, days, earth)
        world[obj.id] = p
        markers.add(
            Marker(
                objectId = obj.id,
                label = obj.name,
                x = 0.0,
                y = 0.0,
                depth = 0.0,
                category = obj.category,
                kind = kindFor(obj.category),
                radius = radiusFor(kindFor(obj.category)),
                alpha = 1.0,
            ),
        )
    }

    // 3) Луны — вокруг родительской планеты (по parentObjectId) или Земли.
    for (obj in objects) {
        if (obj.category != ObjectCategory.MOON) continue
        if (!includedByFraction(obj, objectFractions, focusObjectId)) continue
        val parent = obj.parentObjectId?.let { world[it] } ?: earth
        val orbit = obj.orbitalElements?.toMath()
        val p =
            if (orbit != null) {
                moonPoint3(days, orbit, parent)
            } else {
                moonPoint3(days, OrbitalElements(0.0, 27.32, 0.0, 0.0, 0.0, 0.0), parent)
            }
        world[obj.id] = p
        markers.add(
            Marker(
                objectId = obj.id,
                label = obj.name,
                x = 0.0,
                y = 0.0,
                depth = 0.0,
                category = obj.category,
                kind = MarkerKind.MOON,
                radius = SATELLITE_RADIUS,
                alpha = 1.0,
            ),
        )
    }

    // 4) Проецируем через камеру и применяем прозрачность слоя + детализацию + фокус.
    return markers.map { m ->
        val w = m.objectId?.let { world[it] } ?: Vec3(0.0, 0.0, 0.0)
        val np = project(w, camera)
        val a = (layerAlpha(m.kind, level.toFloat()) * kindDetail(m.kind, camera.zoom) * m.reveal * m.brightness)
            .coerceAtLeast(minAlphaForKind(m.kind))
        val boosted = if (m.objectId == focusObjectId) max(a, 0.95) else a
        m.copy(x = np.x, y = np.y, depth = np.depth, alpha = boosted)
    }
}


/** Позиция Земли — из каталога (по sourceId/имени) или эталона SOLAR_BODIES. */
fun earthWorld(objects: List<SpaceObject>, days: Double, index: SpaceObjectIndex? = null): Vec3 {
    val idx = index ?: SpaceObjectIndex.of(objects)
    val earthObj = idx.bySourceOrName["HORIZONS:399"] ?: idx.bySourceOrName["Земля"]
    val orbit = earthObj?.orbitalElements?.toMath()
        ?: SOLAR_BODIES.firstOrNull { it.name == "Земля" }?.orbit
    return orbit?.let { solarBodyWorld3(days, it) } ?: Vec3(0.0, 0.0, 0.0)
}

/** Мировая позиция любого объекта каталога (для центрирования камеры при фокусе на нём). */
fun objectWorldPosition(
    obj: SpaceObject,
    objects: List<SpaceObject>,
    days: Double,
    index: SpaceObjectIndex? = null,
    orbitShellBase: Double = ORBIT_SHELL_BASE,
): Vec3 {
    val body = SOLAR_BODIES.firstOrNull { it.sourceId == obj.sourceId || it.name == obj.name }
    if (body != null) {
        val orbit = obj.orbitalElements?.toMath() ?: body.orbit
        return if (orbit == null) Vec3(0.0, 0.0, 0.0) else solarBodyWorld3(days, orbit)
    }
    if (obj.category == ObjectCategory.MOON) {
        val idx = index ?: SpaceObjectIndex.of(objects)
        val parent = obj.parentObjectId
            ?.let { pid -> idx.byId[pid] }
            ?.let { objectWorldPosition(it, objects, days, idx, orbitShellBase) }
            ?: earthWorld(objects, days, idx)
        val orbit = obj.orbitalElements?.toMath() ?: OrbitalElements(0.0, 27.32, 0.0, 0.0, 0.0, 0.0)
        return moonPoint3(days, orbit, parent)
    }
    return worldPositionFor(obj, days, earthWorld(objects, days, index), orbitShellBase)
}

/**
 * Начальный зум камеры при фокусе на объекте (переход на карту конкретного объекта).
 * Спутники и луны живут на тесном кольце ([SATELLITE_RING]/[MOON_RING] ~0.05) вокруг
 * родителя — при зуме 1.0 вся их система схлопывается в точку у центра, поэтому их
 * приближаем сильнее всего. Планеты и Солнце/звёзды тоже приближаем заметно, чтобы
 * объект «открылся», а астероиды/кометы — между планетами и спутниками. Все значения
 * в диапазоне камеры (0.2..40).
 */
fun focusZoomFor(obj: SpaceObject): Double = when (obj.category) {
    ObjectCategory.SATELLITE, ObjectCategory.MOON -> 8.0
    ObjectCategory.ASTEROID, ObjectCategory.COMET -> 4.0
    ObjectCategory.PLANET -> 3.0
    ObjectCategory.STAR, ObjectCategory.EXOPLANET -> 2.0
    ObjectCategory.NEBULA, ObjectCategory.GALAXY -> 1.5
}

/** Обратное преобразование к [Vec3.rotate]: переводит «экранный» вектор обратно в мир. */
fun Vec3.unrotate(yaw: Double, pitch: Double): Vec3 {
    val cp = cos(pitch)
    val sp = sin(pitch)
    val y1 = y * cp + z * sp
    val z1 = -y * sp + z * cp
    val cy = cos(yaw)
    val sy = sin(yaw)
    val x2 = x * cy + y1 * sy
    val y2 = -x * sy + y1 * cy
    return Vec3(x2, y2, z1)
}

/**
 * Детерминированные «процедурные» тела дальнего космоса: звёзды/туманности/галактики
 * без названий, раскиданные за пределами каталога, чтобы вселенная ощущалась живой
 * при отдалении. objectId == null — тела не кликабельны, подписи пустые.
 */
fun proceduralUniverseMarkers(camera: Camera, count: Int = 220): List<Marker> {
    val level = levelForZoom(camera.zoom).toFloat()
    return (0 until count).map { i ->
        val kind = when {
            i < 150 -> MarkerKind.STAR
            i < 190 -> MarkerKind.NEBULA
            else -> MarkerKind.GALAXY
        }
        val category = when (kind) {
            MarkerKind.STAR -> ObjectCategory.STAR
            MarkerKind.NEBULA -> ObjectCategory.NEBULA
            else -> ObjectCategory.GALAXY
        }
        val name = "proc$i"
        val (ux, uy, uz) = deterministicUnitVector(name)
        val (_, _, rz) = deterministicUnitVector("$name#r")
        val radius = 1.1 + 2.9 * (0.5 + 0.5 * rz)
        val world = Vec3(ux, uy, uz * 0.5) * radius // сплюснутый «диск» галактики
        val np = project(world, camera)
        Marker(
            objectId = null,
            label = "",
            x = np.x,
            y = np.y,
            depth = np.depth,
            category = category,
            kind = kind,
            radius = DEEP_RADIUS,
            alpha = layerAlpha(kind, level),
        )
    }
}
