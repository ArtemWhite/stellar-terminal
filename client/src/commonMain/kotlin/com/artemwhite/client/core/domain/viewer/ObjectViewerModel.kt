package com.artemwhite.client.core.domain.viewer

import com.artemwhite.client.core.domain.satellite3d.DeterministicRng
import com.artemwhite.client.core.domain.satellite3d.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Чистые данные процедурных сцен просмотрщика (§9.2): модели по типам объектов + генераторы
 * геометрии. Никакого Compose и ввода-вывода — только детерминированные данные по seed объекта.
 * Реальные параметры (радиус/температура/спектральный класс) не выдумываются; единственный
 * «реальный» вход — `periodDays` из орбитальных элементов (скорость вращения). Радиусы и
 * рельеф генерируются процедурно из seed.
 */

/** Базовый тип процедурной сцены объекта. */
sealed interface ObjectViewerModel {
    val maxRadius: Double
}

/** Треугольник по индексам вершин сетки. */
data class TriFace(val a: Int, val b: Int, val c: Int)

/** Смещённая сфера (рельеф): вершины в локальных координатах + треугольные грани. */
data class SphereMesh(
    val vertices: List<P3>,
    val faces: List<TriFace>,
) {
    val maxRadius: Double by lazy {
        vertices.maxOfOrNull { it.length() } ?: 1.0
    }
}

/** Кольцо газового гиганта: внутренний/внешний радиус и прозрачность полосы. */
data class RingBand(val inner: Double, val outer: Double, val alpha: Double)

/** Кратер (вмятина выпекается в рельеф; здесь — метаданные для тестов и отладки). */
data class Crater(val lat: Double, val lon: Double, val radius: Double, val depth: Double)

/** Малая луна на орбите вокруг родителя (для категории MOON). */
data class MoonOrbiter(
    val orbitRadius: Double,
    val radius: Double,
    val phase: Double,
    val speed: Double,
    val tilt: Double,
)

/** Родительская звезда вдали (для категории EXOPLANET). */
data class DistantStar(val direction: P3, val radius: Double)

/** Протуберанец — короткая дуга над поверхностью звезды. */
data class Prominence(val angle: Double, val arcRadius: Double, val height: Double, val thickness: Double)

/** Частица туманности. */
data class Particle(val pos: P3, val size: Double, val alpha: Double, val intensity: Double)

/** Точка галактики. */
data class GalaxyPoint(val pos: P3, val brightness: Double)

/** Шар с рельефом: экзопланета / планета / луна / газовый гигант. */
data class BallModel(
    val mesh: SphereMesh,
    val craters: List<Crater>,
    val rings: List<RingBand>,
    val moons: List<MoonOrbiter>,
    val distantStar: DistantStar?,
    val atmosphere: Boolean,
    val spinSpeed: Double,
) : ObjectViewerModel {
    override val maxRadius: Double get() = mesh.maxRadius
}

/** Звезда: кипящая поверхность + корона + протуберанцы. */
data class StarModel(
    val baseRadius: Double,
    val surfaceSeed: String,
    val prominences: List<Prominence>,
    val coronaStrength: Double,
    val colorSeed: Double,
    val spinSpeed: Double,
) : ObjectViewerModel {
    override val maxRadius: Double get() = baseRadius * 1.7
}

/** Туманность: облако мягких точек + светящееся ядро. */
data class NebulaModel(
    val particles: List<Particle>,
    val coreRadius: Double,
    val extent: Double,
) : ObjectViewerModel {
    override val maxRadius: Double get() = extent
}

/** Галактика: спираль/эллиптическая из десятков тысяч точек. */
data class GalaxyModel(
    val points: List<GalaxyPoint>,
    val spiral: Boolean,
    val armCount: Int,
    val coreRadius: Double,
    val extent: Double,
) : ObjectViewerModel {
    override val maxRadius: Double get() = extent
}

/** Неправильное тело (астероид / ядро кометы): низкополигональная сфера с рельефом. */
data class RockyBodyModel(
    val mesh: SphereMesh,
    val craters: List<Crater>,
    val spinSpeed: Double,
) : ObjectViewerModel {
    override val maxRadius: Double get() = mesh.maxRadius
}

/** Хвост кометы: направление от Солнца + локальные позиции частиц. */
data class TailSpec(
    val direction: P3,
    val length: Double,
    val width: Double,
    val particles: List<P3>,
)

/** Комета: ядро + хвост, сцена отцентрована между ядром и концом хвоста. */
data class CometModel(
    val body: RockyBodyModel,
    val tail: TailSpec,
    override val maxRadius: Double,
) : ObjectViewerModel

/** Нейтральная сцена для типов без просмотрщика (не ошибка). */
data class NeutralModel(
    override val maxRadius: Double = 1.0,
) : ObjectViewerModel

// --- Константы генерации (не литералы в коде построителей) ---

internal const val DEFAULT_BODY_SPIN = 0.25
internal const val GAS_GIANT_CHANCE = 0.45
internal const val SPIRAL_CHANCE = 0.7

// --- Геометрия рельефа ---

/** Единичное направление из сферических координат (lat — широта, lon — долгота). */
internal fun direction(lat: Double, lon: Double): P3 {
    val cl = cos(lat)
    return P3(cl * cos(lon), sin(lat), cl * sin(lon))
}

/**
 * UV-сфера с полюсами-вершинами: (latSegments-1) колец широты по lonSegments вершин + два
 * полюса. [radiusAt] возвращает абсолютный радиус в точке (lat, lon). Требует latSegments >= 3.
 */
internal fun buildSphere(
    latSegments: Int,
    lonSegments: Int,
    radiusAt: (lat: Double, lon: Double) -> Double,
): SphereMesh {
    val vertices = ArrayList<P3>((latSegments - 1) * lonSegments + 2)
    val ringStart = ArrayList<Int>(latSegments - 1)

    // Верхний полюс.
    vertices.add(P3(0.0, radiusAt(PI / 2, 0.0), 0.0))

    // Внутренние кольца широт (без полюсов).
    for (i in 1 until latSegments) {
        ringStart.add(vertices.size)
        val lat = -PI / 2 + PI * i / latSegments
        for (j in 0 until lonSegments) {
            val lon = 2 * PI * j / lonSegments
            vertices.add(direction(lat, lon) * radiusAt(lat, lon))
        }
    }

    // Нижний полюс.
    val bottomIndex = vertices.size
    vertices.add(P3(0.0, radiusAt(-PI / 2, 0.0), 0.0))

    val faces = ArrayList<TriFace>()
    fun ring(i: Int): Int = ringStart[i]

    // Верхняя крышка.
    for (j in 0 until lonSegments) {
        val jn = (j + 1) % lonSegments
        faces.add(TriFace(0, ring(0) + j, ring(0) + jn))
    }
    // Средние квады.
    for (i in 0 until latSegments - 2) {
        for (j in 0 until lonSegments) {
            val jn = (j + 1) % lonSegments
            val a = ring(i) + j
            val b = ring(i) + jn
            val c = ring(i + 1) + jn
            val d = ring(i + 1) + j
            faces.add(TriFace(a, b, c))
            faces.add(TriFace(a, c, d))
        }
    }
    // Нижняя крышка.
    for (j in 0 until lonSegments) {
        val jn = (j + 1) % lonSegments
        faces.add(TriFace(bottomIndex, ring(latSegments - 2) + jn, ring(latSegments - 2) + j))
    }

    return SphereMesh(vertices, faces)
}

/** Рельеф шара: 2D-шум без шва по долготе (cos/sin-обёртка) + полоса по широте. */
internal fun relief(lat: Double, lon: Double, noise: ValueNoise, scale: Double): Double {
    val ring = noise.fbm2D(cos(lon) * scale, sin(lon) * scale, octaves = 4)
    val band = noise.fbm2D(lat * 2.0, sin(lon) * 1.5, octaves = 3)
    return ring + 0.4 * band
}

/** Вмятина кратера (отрицательная внутри, лёгкий приподнятый край) в единицах радиуса. */
internal fun craterDip(lat: Double, lon: Double, c: Crater): Double {
    val dLat = lat - c.lat
    val dLon = lon - c.lon
    val d = sqrt(dLat * dLat + (dLon * cos(lat)) * (dLon * cos(lat)))
    if (d >= c.radius) return 0.0
    val t = d / c.radius
    val bowl = c.depth * (t * t - 1.0)
    val rimT = t - 0.9
    val rim = c.depth * 0.25 * exp(-(rimT * 14.0) * (rimT * 14.0))
    return bowl + rim
}

/** Детерминированный набор кратеров (lat/lon/радиус/глубина). */
internal fun genCraters(rng: DeterministicRng, count: Int): List<Crater> {
    val out = ArrayList<Crater>(count)
    repeat(count) {
        out.add(
            Crater(
                lat = rng.uniform(-1.3, 1.3),
                lon = rng.uniform(0.0, 2.0 * PI),
                radius = rng.uniform(0.08, 0.3),
                depth = rng.uniform(0.06, 0.16),
            ),
        )
    }
    return out
}

/** Кольца газового гиганта: 2–4 полосы между внутренним и внешним радиусом. */
internal fun genRings(rng: DeterministicRng, base: Double): List<RingBand> {
    val ringOuter = base * rng.uniform(1.55, 2.05)
    val ringInner = base * rng.uniform(1.25, 1.45)
    val bandCount = rng.nextInt(3) + 2
    val bands = ArrayList<RingBand>(bandCount)
    for (i in 0 until bandCount) {
        val f0 = i.toDouble() / bandCount
        val f1 = (i + 1.0) / bandCount
        bands.add(
            RingBand(
                inner = ringInner + (ringOuter - ringInner) * f0,
                outer = ringInner + (ringOuter - ringInner) * f1,
                alpha = rng.uniform(0.15, 0.45),
            ),
        )
    }
    return bands
}

/** Частицы хвоста кометы: вдоль направления от Солнца, с разлётом к концу. */
internal fun genTailParticles(
    rng: DeterministicRng,
    direction: P3,
    length: Double,
    width: Double,
    count: Int,
): List<P3> {
    val out = ArrayList<P3>(count)
    for (i in 0 until count) {
        val t = (i + 1.0) / count
        val along = direction * (length * t)
        val off = randomDirection(rng)
        // Проекция случайного направления в плоскость, перпендикулярную хвосту.
        val dot = off.x * direction.x + off.y * direction.y + off.z * direction.z
        val px = off.x - direction.x * dot
        val py = off.y - direction.y * dot
        val pz = off.z - direction.z * dot
        val pl = sqrt(px * px + py * py + pz * pz)
        val k = if (pl < 1e-9) 0.0 else (width * t * rng.uniform(0.2, 1.0)) / pl
        out.add(along + P3(px * k, py * k, pz * k))
    }
    return out
}

/** Скорость вращения тела из периода обращения (сутки); ограничена визуальным диапазоном. */
internal fun spinSpeedFor(periodDays: Double?): Double {
    if (periodDays == null || periodDays <= 0.0) return DEFAULT_BODY_SPIN
    return (0.6 / periodDays).coerceIn(0.02, 1.4)
}

/** Гауссова случайная величина (Box–Muller) от детерминированного ГПСЧ. */
internal fun gauss(rng: DeterministicRng): Double {
    val u1 = max(rng.nextDouble(), 1e-9)
    val u2 = rng.nextDouble()
    return sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
}

/** Единичное случайное направление (равномерно на сфере). */
internal fun randomDirection(rng: DeterministicRng): P3 {
    val x = gauss(rng)
    val y = gauss(rng)
    val z = gauss(rng)
    val n = sqrt(x * x + y * y + z * z)
    val inv = if (n < 1e-9) 1.0 else 1.0 / n
    return P3(x * inv, y * inv, z * inv)
}

/** Смещает сетку на вектор (для центрирования сцены кометы). */
internal fun shiftMesh(mesh: SphereMesh, off: P3): SphereMesh =
    mesh.copy(vertices = mesh.vertices.map { it + off })

/** Неправильное тело (общий генератор для астероида и ядра кометы). */
internal fun rockyBody(
    rng: DeterministicRng,
    id: String,
    prefix: String,
    periodDays: Double?,
): RockyBodyModel {
    val noise = ValueNoise("$prefix-relief:$id")
    val base = rng.uniform(0.8, 1.3)
    val amp = rng.uniform(0.35, 0.6)
    val craters = genCraters(rng, rng.nextInt(6) + 4)
    val mesh = buildSphere(8, 14) { lat, lon ->
        var v = base * (1.0 + relief(lat, lon, noise, 1.9) * amp)
        for (c in craters) v += craterDip(lat, lon, c)
        max(v, base * 0.45)
    }
    return RockyBodyModel(mesh, craters, spinSpeedFor(periodDays))
}

// --- Вспомогательные математические функции (используются построителями) ---

internal fun coreBrightness(r: Double, coreRadius: Double): Double =
    exp(-(r / coreRadius).pow(2.0)) * 0.85

internal fun armBrightness(
    r: Double,
    angle: Double,
    armCount: Int,
    twist: Double,
    scale: Double,
    armWidth: Double,
): Double {
    val base = twist * ln(max(r / scale, 1e-6) + 1.0)
    var best = Double.MAX_VALUE
    for (a in 0 until armCount) {
        val armAngle = a * (2.0 * PI / armCount) + base
        val d = abs(angleDiff(angle, armAngle))
        if (d < best) best = d
    }
    return exp(-(best / armWidth).pow(2.0))
}

internal fun angleDiff(a: Double, b: Double): Double {
    var d = a - b
    while (d > PI) d -= 2 * PI
    while (d < -PI) d += 2 * PI
    return d
}
