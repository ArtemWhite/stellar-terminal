package com.artemwhite.client.core.domain.satellite3d

import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Чистая геометрия процедурных 3D-моделей спутников/станций (без Compose, без ввода-вывода).
 * Модель строится из треугольных граней в локальных координатах; driving-адаптер вращает,
 * проецирует и рисует их. Типы поверхностей задают цвет: BODY — нейтральный металл,
 * PANEL — тёмно-синяя панель с сеткой, ACCENT — акцентный цвет типа (свечение).
 */

/** Локальная 3D-точка модели. */
data class P3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: P3): P3 = P3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: P3): P3 = P3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double): P3 = P3(x * s, y * s, z * s)
    fun length(): Double = sqrt(x * x + y * y + z * z)

    fun rotY(a: Double): P3 {
        val ca = cos(a); val sa = sin(a)
        return P3(x * ca + z * sa, y, -x * sa + z * ca)
    }

    fun rotX(a: Double): P3 {
        val ca = cos(a); val sa = sin(a)
        return P3(x, y * ca - z * sa, y * sa + z * ca)
    }

    fun rotZ(a: Double): P3 {
        val ca = cos(a); val sa = sin(a)
        return P3(x * ca - y * sa, x * sa + y * ca, z)
    }
}

/** Тип поверхности грани (определяет цвет в рендере). */
enum class SurfaceKind { BODY, PANEL, ACCENT }

/** Треугольная грань модели (winding не важен — рендер по глубине, без backface-culling). */
data class Face3(val a: P3, val b: P3, val c: P3, val kind: SurfaceKind)

/**
 * Именованный модуль модели: группа граней, которую можно подсветить кликом и показать
 * её тип. [required] — модуль входит в обязательный силуэт типа (не зависит от seed).
 */
data class Module3(
    val key: String,
    val label: String,
    val required: Boolean,
    val faces: List<Face3>,
)

/** Готовая модель типа: модули + радиус описанной сферы (для камеры и тестов размера). */
data class SatelliteModel3(
    val type: SpaceObjectType,
    val modules: List<Module3>,
) {
    /** Радиус описанной сферы — максимальное расстояние вершины от центра. */
    val maxRadius: Double by lazy {
        modules.asSequence()
            .flatMap { m -> m.faces.asSequence() }
            .flatMap { f -> sequenceOf(f.a, f.b, f.c) }
            .map { it.length() }
            .maxOrNull() ?: 1.0
    }

    fun mandatoryModules(): List<Module3> = modules.filter { it.required }
    fun optionalModules(): List<Module3> = modules.filter { !it.required }
    fun allFaces(): List<Face3> = modules.flatMap { it.faces }
}

/**
 * Детерминированный ГПСЧ: FNV-1a от seed-строки + xorshift32. Один и тот же seed даёт
 * одинаковую последовательность на любой платформе и в любой заход — модель стабильна.
 */
class DeterministicRng(seed: String) {
    private var state = fnv1a(seed)
    init { if (state == 0) state = 0x9e3779b9.toInt() }

    /** Целое в [0, bound). */
    fun nextInt(bound: Int): Int {
        if (bound <= 0) return 0
        return (nextUInt() % bound.toUInt()).toInt()
    }

    /** Дробное в [0, 1). */
    fun nextDouble(): Double = nextUInt().toDouble() / 4294967296.0

    /** Дробное в [min, max). */
    fun uniform(min: Double, max: Double): Double = min + (max - min) * nextDouble()

    /** Случайный элемент списка. */
    fun <T> pick(items: List<T>): T = items[nextInt(items.size)]

    private fun nextUInt(): UInt {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state = x
        if (state == 0) state = 0x9e3779b9.toInt()
        return state.toUInt()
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

// --- Примитивы: функции строят треугольные грани в локальных координатах ---

/** Поворачивает грани на [yaw] (вокруг Y), затем [pitch] (вокруг X), затем [roll] (вокруг Z). */
private fun orient(faces: List<Face3>, yaw: Double, pitch: Double, roll: Double): List<Face3> {
    if (yaw == 0.0 && pitch == 0.0 && roll == 0.0) return faces
    return faces.map { f ->
        val t = { p: P3 -> p.rotY(yaw).rotX(pitch).rotZ(roll) }
        Face3(t(f.a), t(f.b), t(f.c), f.kind)
    }
}

private fun quad(a: P3, b: P3, c: P3, d: P3, kind: SurfaceKind): List<Face3> =
    listOf(Face3(a, b, c, kind), Face3(a, c, d, kind))

/** Параллелепипед с центром [c] и размерами (sx, sy, sz). */
fun boxFaces(
    c: P3,
    sx: Double,
    sy: Double,
    sz: Double,
    kind: SurfaceKind,
    yaw: Double = 0.0,
    pitch: Double = 0.0,
    roll: Double = 0.0,
): List<Face3> {
    val x = sx / 2; val y = sy / 2; val z = sz / 2
    val raw = listOf(
        P3(-x, -y, -z), P3(x, -y, -z), P3(x, y, -z), P3(-x, y, -z),
        P3(-x, -y, z), P3(x, -y, z), P3(x, y, z), P3(-x, y, z),
    )
    val p = raw.map { c + it }
    val faces = quad(p[4], p[5], p[6], p[7], kind) + // +z
        quad(p[1], p[0], p[3], p[2], kind) +         // -z
        quad(p[5], p[1], p[2], p[6], kind) +         // +x
        quad(p[0], p[4], p[7], p[3], kind) +         // -x
        quad(p[7], p[6], p[2], p[3], kind) +         // +y
        quad(p[0], p[1], p[5], p[4], kind)           // -y
    return orient(faces, yaw, pitch, roll)
}

/** Цилиндр вдоль оси Y: [base] — центр нижнего основания. */
fun cylinderFaces(
    base: P3,
    radius: Double,
    height: Double,
    kind: SurfaceKind,
    segments: Int = 8,
    yaw: Double = 0.0,
    pitch: Double = 0.0,
    roll: Double = 0.0,
): List<Face3> {
    val ring = (0 until segments).map { i ->
        val a = 2 * PI * i / segments
        base + P3(radius * cos(a), 0.0, radius * sin(a))
    }
    val top = ring.map { it + P3(0.0, height, 0.0) }
    val side = (0 until segments).flatMap { i ->
        val j = (i + 1) % segments
        quad(ring[i], ring[j], top[j], top[i], kind)
    }
    val bottom = (1 until segments - 1).map { i -> Face3(ring[0], ring[i], ring[i + 1], kind) }
    val topCap = (1 until segments - 1).map { i -> Face3(top[0], top[i + 1], top[i], kind) }
    return orient(side + bottom + topCap, yaw, pitch, roll)
}

/** Конус/параболоид-«тарелка»: [rimCenter] — центр основания, [tip] — вершина (в сторону раскрыва). */
fun coneFaces(
    rimCenter: P3,
    rimRadius: Double,
    tip: P3,
    kind: SurfaceKind,
    segments: Int = 10,
    yaw: Double = 0.0,
    pitch: Double = 0.0,
    roll: Double = 0.0,
): List<Face3> {
    val rim = (0 until segments).map { i ->
        val a = 2 * PI * i / segments
        rimCenter + P3(rimRadius * cos(a), rimRadius * sin(a), 0.0)
    }
    val side = (0 until segments).flatMap { i ->
        val j = (i + 1) % segments
        listOf(Face3(tip, rim[i], rim[j], kind), Face3(rimCenter, rim[j], rim[i], kind))
    }
    return orient(side, yaw, pitch, roll)
}

/** Тонкая плоская панель (солнечная/радиатор) — параллелепипед малой толщины. */
fun panelFaces(c: P3, w: Double, h: Double, kind: SurfaceKind, yaw: Double = 0.0, pitch: Double = 0.0, roll: Double = 0.0): List<Face3> =
    boxFaces(c, w, 0.06, h, kind, yaw, pitch, roll)

/** Тонкий стержень/мачта вдоль оси Y. */
fun rodFaces(c: P3, radius: Double, length: Double, kind: SurfaceKind, yaw: Double = 0.0, pitch: Double = 0.0, roll: Double = 0.0): List<Face3> =
    cylinderFaces(c - P3(0.0, length / 2, 0.0), radius, length, kind, segments = 6, yaw = yaw, pitch = pitch, roll = roll)
