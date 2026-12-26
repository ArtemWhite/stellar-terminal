package com.artemwhite.client.core.domain.viewer

import kotlin.math.floor

/**
 * Детерминированный value-noise (1D/2D) для процедурных сцен (§9.2). Значения шума строятся
 * на целочисленной решётке: FNV-подобное хеширование узла от seed-строки + финальное
 * перемешивание (аваланш), затем билинейная интерполяция со сглаживанием. Один и тот же seed
 * даёт одинаковую последовательность значений на любой платформе. Значения нормированы в
 * диапазон [-1, 1]; `fbm` (фрактальный броуновский шум) тоже нормирован в [-1, 1].
 */
class ValueNoise(seed: String) {

    private val seedHash: Int = fnv1a(seed)

    /** 1D value-noise в диапазоне [-1, 1]. */
    fun noise1D(x: Double): Double {
        val xi = latticeIndex(x)
        val xf = x - floor(x)
        val v0 = latticeValue(xi, 0)
        val v1 = latticeValue(xi + 1, 0)
        val u = smooth(xf)
        return lerp(v0, v1, u) * 2.0 - 1.0
    }

    /** 2D value-noise в диапазоне [-1, 1]. */
    fun noise2D(x: Double, y: Double): Double {
        val xi = latticeIndex(x)
        val yi = latticeIndex(y)
        val xf = x - floor(x)
        val yf = y - floor(y)
        val v00 = latticeValue(xi, yi)
        val v10 = latticeValue(xi + 1, yi)
        val v01 = latticeValue(xi, yi + 1)
        val v11 = latticeValue(xi + 1, yi + 1)
        val u = smooth(xf)
        val v = smooth(yf)
        val a = lerp(v00, v10, u)
        val b = lerp(v01, v11, u)
        return lerp(a, b, v) * 2.0 - 1.0
    }

    /** Фрактальный броуновский шум 1D, нормирован в [-1, 1]. */
    fun fbm1D(
        x: Double,
        octaves: Int = 4,
        lacunarity: Double = 2.0,
        gain: Double = 0.5,
    ): Double {
        var amp = 1.0
        var freq = 1.0
        var sum = 0.0
        var norm = 0.0
        repeat(octaves) {
            sum += noise1D(x * freq) * amp
            norm += amp
            amp *= gain
            freq *= lacunarity
        }
        return if (norm == 0.0) 0.0 else sum / norm
    }

    /** Фрактальный броуновский шум 2D, нормирован в [-1, 1]. */
    fun fbm2D(
        x: Double,
        y: Double,
        octaves: Int = 4,
        lacunarity: Double = 2.0,
        gain: Double = 0.5,
    ): Double {
        var amp = 1.0
        var freq = 1.0
        var sum = 0.0
        var norm = 0.0
        repeat(octaves) {
            sum += noise2D(x * freq, y * freq) * amp
            norm += amp
            amp *= gain
            freq *= lacunarity
        }
        return if (norm == 0.0) 0.0 else sum / norm
    }

    /** Значение решётки в узле (ix, iy) в диапазоне [0, 1). */
    private fun latticeValue(ix: Int, iy: Int): Double {
        var h = seedHash
        h = (h xor ix) * FNV_PRIME
        h = (h xor iy) * FNV_PRIME
        // Аваланш — равномерно перемешивает биты перед приведением к [0, 1).
        h = h xor (h ushr 16)
        h *= AVALANCHE_A
        h = h xor (h ushr 13)
        h *= AVALANCHE_B
        h = h xor (h ushr 16)
        return h.toUInt().toDouble() / 4294967296.0
    }

    private fun smooth(t: Double): Double = t * t * (3.0 - 2.0 * t)

    private fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

    /**
     * Индекс решётки по координате: `floor(x)` приводится по модулю [LATTICE_MOD], чтобы
     * координаты за пределами Int-диапазона не переполняли `toInt()` и не ломали нормировку
     * шума. Дробная часть для интерполяции считается отдельно (`x - floor(x)`), поэтому для
     * обычных (малых) координат поведение не меняется.
     */
    private fun latticeIndex(x: Double): Int = floor(x).mod(LATTICE_MOD).toInt()

    private companion object {
        const val FNV_PRIME = 16777619
        const val LATTICE_MOD = 1_000_003.0 // простое число — период решётки для больших координат
        val AVALANCHE_A = 0x85EBCA77.toInt() // 2246822519
        val AVALANCHE_B = 0xC2B2AE3D.toInt() // 3266489917
    }
}

private fun fnv1a(s: String): Int {
    var h = 0x811c9dc5.toInt()
    for (b in s.encodeToByteArray()) {
        h = h xor b.toInt()
        h *= 16777619
    }
    return h
}
