package com.artemwhite.client.core.domain.spacemap

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Чистая математика батч-рендера спутникового роя и каркаса Земли (без Compose).
 * Вынесена из презентационного слоя, чтобы квантование яркости, затенение телом
 * Земли и конвертация (lon,lat)→сфера были тестируемыми и не зависели от DrawScope.
 */

/** Число корзин яркости спутника для батч-отрисовки точками. */
const val SATELLITE_BRIGHTNESS_BUCKETS = 3

/**
 * Корзина яркости [0..2] (dim → mid → bright) по значению [brightness] в [0..1].
 * Квантование нужно, чтобы «размер/яркость по seed» (`satelliteBrightness`) рисовать
 * одним вызовом `drawPoints` на корзину, а не по точке.
 */
fun satelliteBrightnessBucket(brightness: Double): Int =
    (brightness.coerceIn(0.0, 1.0) * SATELLITE_BRIGHTNESS_BUCKETS)
        .toInt()
        .coerceIn(0, SATELLITE_BRIGHTNESS_BUCKETS - 1)

/** Доля экранного радиуса Земли, ниже которой точка «позади» считается заслонённой телом. */
const val SATELLITE_OCCLUSION_INNER = 0.9

/** Множитель яркости полностью заслонённой точки (едва видна сквозь тело Земли). */
const val SATELLITE_OCCLUDED_DIM = 0.12

/** Множитель яркости точки за лимбом (видна вокруг края, приглушена глубиной). */
const val SATELLITE_LIMB_DIM = 0.6

/** Класс затенения спутника телом Земли (для выбора корзины при батч-отрисовке). */
enum class SatelliteOcclusion { FRONT, LIMB, OCCLUDED }

/**
 * Классифицирует спутник относительно диска Земли по глубине и экранной позиции.
 *
 * - [SatelliteOcclusion.FRONT] — точка спереди Земли (глубина не дальше центра планеты).
 * - [SatelliteOcclusion.LIMB] — позади, но у/за краем диска (видна вокруг лимба).
 * - [SatelliteOcclusion.OCCLUDED] — позади и внутри диска (заслонена телом).
 *
 * [depth]/[earthDepth] — проекционная глубина (z из [project]); [screenDist] — расстояние
 * от экранной позиции точки до экранного центра Земли; [earthScreenR] — экранный радиус
 * диска Земли (в тех же нормализованных единицах).
 */
fun satelliteOcclusion(depth: Double, earthDepth: Double, screenDist: Double, earthScreenR: Double): SatelliteOcclusion {
    if (depth <= earthDepth || earthScreenR <= 0.0) return SatelliteOcclusion.FRONT
    val edge = screenDist / earthScreenR
    return if (edge >= SATELLITE_OCCLUSION_INNER) SatelliteOcclusion.LIMB else SatelliteOcclusion.OCCLUDED
}

/**
 * Плавный множитель яркости [0..1] с учётом затенения телом Земли (smoothstep у лимба,
 * без ступеней). Спереди — 1.0; позади — от [SATELLITE_OCCLUDED_DIM] (внутри диска) до
 * [SATELLITE_LIMB_DIM] (за краем). Монотонно растёт с [screenDist].
 */
fun satelliteDimFactor(depth: Double, earthDepth: Double, screenDist: Double, earthScreenR: Double): Double {
    if (depth <= earthDepth || earthScreenR <= 0.0) return 1.0
    val edge = screenDist / earthScreenR
    val t = ((edge - SATELLITE_OCCLUSION_INNER) / (1.15 - SATELLITE_OCCLUSION_INNER)).coerceIn(0.0, 1.0)
    val s = t * t * (3.0 - 2.0 * t) // smoothstep
    return SATELLITE_OCCLUDED_DIM + (SATELLITE_LIMB_DIM - SATELLITE_OCCLUDED_DIM) * s
}

/**
 * Переводит гео-координаты береговой линии в точку на единичной сфере (локальная
 * система Земли): +X — нулевой меридиан на экваторе, +Z — северный полюс. При рисовании
 * каркаса Земли точка домножается на [EARTH_RADIUS], складывается с позицией Земли и
 * проецируется той же камерой.
 */
fun lonLatToSphere(lonDeg: Double, latDeg: Double): Vec3 {
    val lon = lonDeg * PI / 180.0
    val lat = latDeg * PI / 180.0
    return Vec3(cos(lat) * cos(lon), cos(lat) * sin(lon), sin(lat))
}

/**
 * True, если точка полностью заслонена телом Земли (за центром планеты и внутри её
 * экранного диска). Обёртка над [satelliteOcclusion] для единой семантики в рендере и
 * hit-test'е: LIMB-точки (за краем диска) НЕ считаются заслонёнными — у края они видны.
 */
fun pointOccludedByEarth(depth: Double, earthDepth: Double, screenDist: Double, earthScreenR: Double): Boolean =
    satelliteOcclusion(depth, earthDepth, screenDist, earthScreenR) == SatelliteOcclusion.OCCLUDED

/**
 * Клиппинг 3D-отрезка `a→b` непрозрачным диском Земли: возвращает видимые под-отрезки
 * (в исходных мировых координатах [Vec3]), скрывая часть позади диска. Ортографическая
 * проекция аффинна, поэтому глубина и экранные координаты линейны по параметру `t`, и
 * пересечения с диском находятся как пересечение отрезка и окружности в экранных
 * единицах, после чего `t` маппится обратно в мир линейной интерполяцией.
 *
 * Гарантии: вырожденный отрезок (a == b), отсутствие пересечения и касание диска не дают
 * NaN — окружность пересекается только при невырожденном направлении и неотрицательном
 * дискриминанте, а между соседними точками разрыва видимость оценивается по середине.
 */
fun clipSegmentByEarth(a: Vec3, b: Vec3, camera: Camera, earth: Vec3): List<Pair<Vec3, Vec3>> {
    val na = project(a, camera)
    val nb = project(b, camera)
    val ne = project(earth, camera)
    val earthScreenR = EARTH_RADIUS * camera.zoom
    if (earthScreenR <= 0.0) return listOf(a to b)

    // Точка заслонена: строго за центром Земли и строго внутри её экранного диска.
    fun occluded(x: Double, y: Double, depth: Double): Boolean {
        if (depth <= ne.depth) return false
        val dx = x - ne.x
        val dy = y - ne.y
        return dx * dx + dy * dy < earthScreenR * earthScreenR
    }

    val ax = na.x
    val ay = na.y
    val ad = na.depth
    val bx = nb.x
    val by = nb.y
    val bd = nb.depth
    val dx = bx - ax
    val dy = by - ay

    val aOcc = occluded(ax, ay, ad)
    val bOcc = occluded(bx, by, bd)

    // Оба конца видимы: отрезок целиком видим, если оба конца спереди, либо середина
    // не проваливается за диск (хорда позади Земли, но вне её тела).
    if (!aOcc && !bOcc) {
        if (ad <= ne.depth && bd <= ne.depth) return listOf(a to b)
        val midX = ax + dx * 0.5
        val midY = ay + dy * 0.5
        val midD = ad + (bd - ad) * 0.5
        if (!occluded(midX, midY, midD)) return listOf(a to b)
    }

    // Точки разрыва видимости: концы отрезка + пересечения с диском (окружностью).
    val ts = sortedSetOf(0.0, 1.0)
    val fx = ax - ne.x
    val fy = ay - ne.y
    val r2 = earthScreenR * earthScreenR
    val aq = dx * dx + dy * dy
    if (aq > 1e-12) {
        val bq = 2.0 * (fx * dx + fy * dy)
        val cq = fx * fx + fy * fy - r2
        val disc = bq * bq - 4.0 * aq * cq
        if (disc >= 0.0) {
            val sq = sqrt(disc)
            val t1 = (-bq - sq) / (2.0 * aq)
            val t2 = (-bq + sq) / (2.0 * aq)
            if (t1 in 0.0..1.0) ts.add(t1)
            if (t2 in 0.0..1.0) ts.add(t2)
        }
    }

    val out = mutableListOf<Pair<Vec3, Vec3>>()
    val tList = ts.toList()
    for (i in 0 until tList.size - 1) {
        val t0 = tList[i]
        val t1 = tList[i + 1]
        if (t1 - t0 < 1e-12) continue
        val tm = (t0 + t1) * 0.5
        val mx = ax + dx * tm
        val my = ay + dy * tm
        val md = ad + (bd - ad) * tm
        if (occluded(mx, my, md)) continue
        out.add((a + (b - a) * t0) to (a + (b - a) * t1))
    }
    return out
}

/** Порог общего числа спутников в рое, выше которого точки начинают слегка приглушаться. */
const val SWARM_DIM_START = 2000

/** Минимальный множитель яркости роя при очень большом числе точек (мягкий, не до нуля). */
const val SWARM_DIM_FLOOR = 0.5f

/**
 * Множитель приглушения точек роя при большом общем числе спутников: выше [SWARM_DIM_START]
 * яркость плавно снижается (но не ниже [SWARM_DIM_FLOOR]), чтобы рой в 10k точек не слепил
 * и при этом оставался батч-отрисовкой (`drawPoints`), без перехода на поточечный рендер.
 */
fun satelliteSwarmDimFactor(count: Int): Float {
    if (count <= SWARM_DIM_START) return 1f
    return (1f / (1f + 0.0001f * (count - SWARM_DIM_START))).coerceAtLeast(SWARM_DIM_FLOOR)
}
