package com.artemwhite.client.core.domain.spacemap

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
