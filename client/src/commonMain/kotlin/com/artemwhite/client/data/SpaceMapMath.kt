package com.artemwhite.client.data

import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.OrbitalElements as ModelOrbitalElements
import com.artemwhite.client.data.model.SpaceObject
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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

/** Радиусы маркеров в нормализованных единицах. */
const val SUN_RADIUS = 0.050
const val PLANET_RADIUS = 0.018
const val SATELLITE_RADIUS = 0.011
const val DEEP_RADIUS = 0.009

/** Визуальный радиус орбиты спутника вокруг Земли (в нормированных единицах). */
const val SATELLITE_RING = 0.055

/** Визуальный радиус орбиты луны вокруг планеты (в нормированных единицах). */
const val MOON_RING = 0.045

/** Радиус «пояса» астероидов/комет (между Марсом и Юпитером). */
private const val BELT_RADIUS = 0.52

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

/** Радиальная (sqrt) шкала отображения: сжимает внешние орбиты, раздвигая внутренние. */
fun radialScale(semiMajorAxisAu: Double): Double {
    if (semiMajorAxisAu <= 0.0) return 0.0
    return sqrt(semiMajorAxisAu / A_MAX) * RADIAL_MARGIN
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

/** Позиция спутника Земли — детерминированная точка на малом кольце вокруг Земли. */
fun satellitePoint3(name: String, days: Double, earth: Vec3): Vec3 {
    val psi = deterministicAngle(name)
    return earth + Vec3(SATELLITE_RING * cos(psi), SATELLITE_RING * sin(psi), 0.0)
}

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
private fun includedByFraction(obj: SpaceObject, fractions: Map<MarkerKind, Double>, focusObjectId: String?): Boolean {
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
)

/** Прозрачность слоя в зависимости от уровня масштаба (0 = Солнечная система, 1 = Галактика, 2 = Вселенная). */
// LOD отключён по требованию: все слои видны на любом масштабе.
fun layerAlpha(kind: MarkerKind, level: Float): Double = 1.0

/**
 * Детализация по зуму: луны и спутники проявляются при приближении (zoom > 1).
 * Возвращает множитель прозрачности [0.35..1.0].
 */
// Детализация по зуму отключена: луны и спутники видны всегда.
fun kindDetail(kind: MarkerKind, zoom: Double): Double = 1.0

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
): Vec3 {
    val orbit = obj.orbitalElements?.toMath()
    return when (obj.category) {
        ObjectCategory.SATELLITE -> satellitePoint3(obj.name, days, earth)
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
 */
fun buildMarkers(
    objects: List<SpaceObject>,
    days: Double,
    camera: Camera,
    focusObjectId: String? = null,
    objectFractions: Map<MarkerKind, Double> = emptyMap(),
): List<Marker> {
    val level = levelForZoom(camera.zoom)
    val world = mutableMapOf<String, Vec3>()
    val matchedIds = mutableSetOf<String>()
    val markers = mutableListOf<Marker>()

    // 1) Солнце и планеты — эталонные тела; при наличии в каталоге — кликабельны.
    // Позиция пишется в `world` всегда (по id каталога или по sourceId эталона),
    // иначе несовпавшие с каталогом тела схлопнулись бы в центр карты.
    for (body in SOLAR_BODIES) {
        val obj = objects.firstOrNull { it.sourceId == body.sourceId || it.name == body.name }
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
    val earth = earthWorld(objects, days)

    // 2) Остальные объекты каталога (кроме лун — они требуют родителя).
    for (obj in objects) {
        if (obj.id in matchedIds) continue
        if (obj.category == ObjectCategory.MOON) continue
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
        val a = layerAlpha(m.kind, level.toFloat()) * kindDetail(m.kind, camera.zoom)
        val boosted = if (m.objectId == focusObjectId) max(a, 0.95) else a
        m.copy(x = np.x, y = np.y, depth = np.depth, alpha = boosted)
    }
}


/** Позиция Земли — из каталога (по sourceId/имени) или эталона SOLAR_BODIES. */
fun earthWorld(objects: List<SpaceObject>, days: Double): Vec3 {
    val earthObj = objects.firstOrNull { it.sourceId == "HORIZONS:399" || it.name == "Земля" }
    val orbit = earthObj?.orbitalElements?.toMath()
        ?: SOLAR_BODIES.firstOrNull { it.name == "Земля" }?.orbit
    return orbit?.let { solarBodyWorld3(days, it) } ?: Vec3(0.0, 0.0, 0.0)
}

/** Мировая позиция любого объекта каталога (для центрирования камеры при фокусе на нём). */
fun objectWorldPosition(obj: SpaceObject, objects: List<SpaceObject>, days: Double): Vec3 {
    val body = SOLAR_BODIES.firstOrNull { it.sourceId == obj.sourceId || it.name == obj.name }
    if (body != null) {
        val orbit = obj.orbitalElements?.toMath() ?: body.orbit
        return if (orbit == null) Vec3(0.0, 0.0, 0.0) else solarBodyWorld3(days, orbit)
    }
    if (obj.category == ObjectCategory.MOON) {
        val parent = obj.parentObjectId
            ?.let { pid -> objects.firstOrNull { it.id == pid } }
            ?.let { objectWorldPosition(it, objects, days) }
            ?: earthWorld(objects, days)
        val orbit = obj.orbitalElements?.toMath() ?: OrbitalElements(0.0, 27.32, 0.0, 0.0, 0.0, 0.0)
        return moonPoint3(days, orbit, parent)
    }
    return worldPositionFor(obj, days, earthWorld(objects, days))
}

/**
 * Начальный зум камеры при фокусе на объекте (переход на карту конкретного объекта).
 * Спутники и луны живут на тесном кольце ([SATELLITE_RING]/[MOON_RING] ~0.05) вокруг
 * родителя — при зумe 1.0 вся их система схлопывается в точку у центра. Поэтому
 * подсистемы приближаем сильнее, чтобы объекты разошлись и карта отображалась хорошо.
 */
fun focusZoomFor(obj: SpaceObject): Double = when (obj.category) {
    ObjectCategory.SATELLITE, ObjectCategory.MOON -> 5.0
    else -> 1.0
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
