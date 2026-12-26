package com.artemwhite.client.core.domain.satellite3d

import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import kotlin.math.PI

/**
 * Построители процедурных 3D-моделей по визуальному типу. Один построитель на тип,
 * типы не знают друг о друге; регистр выбирает построитель по [SpaceObjectType] без
 * if/switch по типу. Детерминированная случайность: seed = «тип:id»; один и тот же объект
 * даёт одинаковую модель в каждый заход. Обязательные модули фиксированы на тип (силуэт),
 * опциональные — выбираются 2–4 из пула с вариацией позиции/поворота/размера.
 */

/** Построитель модели одного типа: обязательный силуэт + пул опциональных модулей. */
interface SatelliteModelBuilder {
    val type: SpaceObjectType
    /** Обязательные модули (всегда есть; задают узнаваемый силуэт типа). */
    fun mandatory(): List<Module3>
    /** Пул опциональных модулей (выборка + вариация по seed). */
    fun optionalPool(): List<Module3>
}

// --- Общие конструкторы модулей ---

private fun mod(key: String, label: String, required: Boolean, faces: List<Face3>) =
    Module3(key, label, required, faces)

private fun body(key: String, label: String, c: P3, sx: Double, sy: Double, sz: Double): Module3 =
    mod(key, label, true, boxFaces(c, sx, sy, sz, SurfaceKind.BODY))

private fun wing(key: String, label: String, c: P3, span: Double, height: Double, required: Boolean): Module3 =
    mod(key, label, required, boxFaces(c, span, height, 0.06, SurfaceKind.PANEL))

private fun dish(key: String, label: String, c: P3, r: Double, depth: Double, yaw: Double = 0.0, pitch: Double = 0.0): Module3 =
    mod(key, label, false, coneFaces(c, r, c + P3(0.0, 0.0, depth), SurfaceKind.BODY, yaw = yaw, pitch = pitch))

private fun horn(key: String, label: String, c: P3, r: Double, len: Double, yaw: Double = 0.0): Module3 =
    mod(key, label, false, coneFaces(c, r, c + P3(0.0, 0.0, len), SurfaceKind.ACCENT, yaw = yaw))

private fun cylAlongY(c: P3, r: Double, len: Double, kind: SurfaceKind): List<Face3> =
    cylinderFaces(c - P3(0.0, len / 2, 0.0), r, len, kind)

private fun cylAlongX(c: P3, r: Double, len: Double, kind: SurfaceKind): List<Face3> =
    cylinderFaces(c + P3(-len / 2, 0.0, 0.0), r, len, kind, roll = -PI / 2)

private fun cylAlongZ(c: P3, r: Double, len: Double, kind: SurfaceKind): List<Face3> =
    cylinderFaces(c + P3(0.0, 0.0, -len / 2), r, len, kind, pitch = PI / 2)

// --- STARLINK: плоская плита, одна большая панель сбоку, плоская фазированная решётка ---

private object StarlinkBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.STARLINK
    override fun mandatory(): List<Module3> = listOf(
        body("body", "Корпус", P3(0.0, 0.0, 0.0), 1.4, 0.25, 0.7),
        wing("solar", "Солнечная панель", P3(1.25, 0.0, 0.0), 1.2, 0.6, true),
        mod("phased-array", "Фазированная решётка", true, boxFaces(P3(0.0, 0.0, -0.4), 1.0, 0.18, 0.05, SurfaceKind.PANEL)),
    )
    override fun optionalPool(): List<Module3> = listOf(
        mod("ion-engine", "Ионный двигатель", false, cylAlongZ(P3(0.0, 0.0, 0.4), 0.12, 0.32, SurfaceKind.ACCENT)),
        mod("star-sensor", "Звёздный датчик", false, boxFaces(P3(0.25, 0.22, 0.1), 0.16, 0.1, 0.1, SurfaceKind.ACCENT)),
        mod(
            "laser-terminal", "Лазерный терминал", false,
            boxFaces(P3(-0.35, 0.2, 0.1), 0.16, 0.16, 0.16, SurfaceKind.ACCENT) +
                cylAlongY(P3(-0.35, 0.34, 0.1), 0.06, 0.18, SurfaceKind.BODY),
        ),
        mod("radiator", "Радиатор", false, boxFaces(P3(-0.6, 0.0, 0.35), 0.4, 0.3, 0.05, SurfaceKind.PANEL)),
    )
}

// --- ONEWEB: куб, две симметричные панели ---

private object OnewebBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.ONEWEB
    override fun mandatory(): List<Module3> = listOf(
        body("body", "Корпус", P3(0.0, 0.0, 0.0), 0.9, 0.9, 0.9),
        wing("solar-a", "Солнечная панель", P3(0.85, 0.0, 0.0), 0.9, 0.65, true),
        wing("solar-b", "Солнечная панель", P3(-0.85, 0.0, 0.0), 0.9, 0.65, true),
    )
    override fun optionalPool(): List<Module3> = listOf(
        dish("dish", "Антенна", P3(0.0, 0.25, 0.55), 0.24, 0.2),
        mod("mast", "Мачта", false, cylAlongY(P3(0.2, 0.5, -0.2), 0.05, 0.5, SurfaceKind.BODY)),
        mod("radiator", "Радиатор", false, boxFaces(P3(0.0, -0.55, 0.0), 0.45, 0.3, 0.05, SurfaceKind.PANEL)),
        mod("orient-sensor", "Датчик ориентации", false, boxFaces(P3(-0.3, 0.55, 0.0), 0.15, 0.12, 0.12, SurfaceKind.ACCENT)),
    )
}

// --- GNSS: призма, две длинные узкие панели, решётка навигационных антенн снизу ---

private object GnssBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.GNSS
    override fun mandatory(): List<Module3> = listOf(
        body("body", "Корпус", P3(0.0, 0.0, 0.0), 0.7, 0.9, 1.0),
        wing("solar-a", "Солнечная панель", P3(0.8, 0.0, 0.0), 1.1, 0.2, true),
        wing("solar-b", "Солнечная панель", P3(-0.8, 0.0, 0.0), 1.1, 0.2, true),
        mod(
            "nav-antenna", "Навигационная антенна", true,
            boxFaces(P3(0.0, -0.52, 0.0), 0.5, 0.1, 0.4, SurfaceKind.ACCENT) +
                listOf(-0.16, 0.0, 0.16).flatMap { x ->
                    cylAlongY(P3(x, -0.6, 0.0), 0.04, 0.12, SurfaceKind.BODY)
                },
        ),
    )
    override fun optionalPool(): List<Module3> = listOf(
        mod("retroreflector", "Ретрорефлектор", false, boxFaces(P3(0.2, 0.5, 0.4), 0.14, 0.1, 0.14, SurfaceKind.ACCENT)),
        dish("dish", "Антенна", P3(0.0, 0.5, -0.6), 0.22, 0.18),
        mod("mast", "Мачта", false, cylAlongY(P3(-0.2, 0.5, -0.3), 0.05, 0.4, SurfaceKind.BODY)),
        mod(
            "tanks", "Топливные баки", false,
            cylAlongX(P3(0.0, -0.4, 0.5), 0.1, 0.3, SurfaceKind.BODY) +
                cylAlongX(P3(0.0, -0.4, 0.28), 0.1, 0.3, SurfaceKind.BODY),
        ),
    )
}

// --- WEATHER: цилиндр/призма, одно крыло, вращающийся радиометр ---

private object WeatherBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.WEATHER
    override fun mandatory(): List<Module3> = listOf(
        mod("body", "Корпус", true, cylinderFaces(P3(0.0, -0.45, 0.0), 0.42, 0.9, SurfaceKind.BODY)),
        wing("solar", "Солнечная панель", P3(0.95, 0.0, 0.0), 1.1, 0.7, true),
        mod(
            "radiometer", "Сканирующий радиометр", true,
            cylAlongY(P3(0.0, 0.5, 0.0), 0.28, 0.22, SurfaceKind.BODY) +
                coneFaces(P3(0.0, 0.62, 0.0), 0.24, P3(0.0, 0.62, 0.28), SurfaceKind.ACCENT),
        ),
    )
    override fun optionalPool(): List<Module3> = listOf(
        dish("dish", "Антенна", P3(0.0, 0.0, -0.65), 0.26, 0.22),
        mod("optical", "Оптический блок", false, boxFaces(P3(-0.5, -0.1, 0.4), 0.22, 0.22, 0.3, SurfaceKind.ACCENT)),
        mod("sensors", "Датчики", false, boxFaces(P3(0.45, -0.2, 0.5), 0.2, 0.14, 0.2, SurfaceKind.ACCENT)),
        mod("rod", "Штанга", false, cylAlongX(P3(0.0, 0.0, 0.6), 0.05, 0.5, SurfaceKind.BODY)),
    )
}

// --- GEO: крупный корпус, два больших крыла, большой сетчатый рефлектор ---

private object GeoBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.GEO
    override fun mandatory(): List<Module3> = listOf(
        body("body", "Корпус", P3(0.0, 0.0, 0.0), 1.6, 1.2, 1.2),
        wing("solar-a", "Солнечная панель", P3(1.85, 0.0, 0.0), 1.7, 1.0, true),
        wing("solar-b", "Солнечная панель", P3(-1.85, 0.0, 0.0), 1.7, 1.0, true),
        mod("reflector", "Рефлектор", true, coneFaces(P3(0.0, 0.0, 0.8), 0.75, P3(0.0, 0.0, 1.3), SurfaceKind.BODY)),
    )
    override fun optionalPool(): List<Module3> = listOf(
        dish("dish-small", "Антенна", P3(0.6, 0.4, -0.7), 0.22, 0.18),
        horn("horn-a", "Рупорная антенна", P3(-0.6, 0.4, -0.7), 0.12, 0.24),
        horn("horn-b", "Рупорная антенна", P3(-0.6, -0.4, -0.7), 0.12, 0.24, yaw = PI),
        mod("radiator", "Радиатор", false, boxFaces(P3(0.5, -0.7, 0.0), 0.6, 0.4, 0.05, SurfaceKind.PANEL)),
        mod("rod", "Штанга", false, cylAlongY(P3(0.7, 0.0, -0.4), 0.05, 0.5, SurfaceKind.BODY)),
        mod("propulsion", "Двигательный блок", false, cylAlongZ(P3(0.0, -0.4, 0.65), 0.22, 0.4, SurfaceKind.ACCENT)),
    )
}

// --- OTHER_SAT: универсальный корпус с 1–2 панелями + общий набор ---

private object OtherSatBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.OTHER_SAT
    override fun mandatory(): List<Module3> = listOf(
        body("body", "Корпус", P3(0.0, 0.0, 0.0), 0.8, 0.8, 1.0),
        wing("solar-a", "Солнечная панель", P3(0.9, 0.0, 0.0), 0.85, 0.6, true),
    )
    override fun optionalPool(): List<Module3> = listOf(
        wing("solar-b", "Солнечная панель", P3(-0.9, 0.0, 0.0), 0.85, 0.6, false),
        dish("dish", "Антенна", P3(0.0, 0.3, -0.6), 0.22, 0.18),
        mod("engine", "Двигатель", false, cylAlongZ(P3(0.0, -0.1, 0.6), 0.14, 0.3, SurfaceKind.ACCENT)),
        mod("radiator", "Радиатор", false, boxFaces(P3(-0.4, -0.5, 0.3), 0.4, 0.3, 0.05, SurfaceKind.PANEL)),
        mod("sensor", "Датчик", false, boxFaces(P3(0.3, 0.45, 0.3), 0.14, 0.14, 0.14, SurfaceKind.ACCENT)),
        mod("mast", "Мачта", false, cylAlongY(P3(-0.3, 0.0, -0.4), 0.05, 0.4, SurfaceKind.BODY)),
    )
}

// --- СТАНЦИИ: крупный узнаваемый силуэт. Известные станции — фиксированные пресеты. ---

private object StationBuilder : SatelliteModelBuilder {
    override val type = SpaceObjectType.STATION
    override fun mandatory(): List<Module3> = listOf(
        mod("truss", "Ферма", true, boxFaces(P3(0.0, 0.0, 0.0), 6.0, 0.4, 0.4, SurfaceKind.BODY)),
        mod("core", "Жилой модуль", true, cylAlongX(P3(0.0, 0.6, 0.0), 0.5, 2.6, SurfaceKind.BODY)),
        mod("node-a", "Узловой модуль", true, boxFaces(P3(-1.1, 0.6, 0.0), 0.7, 0.7, 0.7, SurfaceKind.BODY)),
        mod("node-b", "Узловой модуль", true, boxFaces(P3(1.1, 0.6, 0.0), 0.7, 0.7, 0.7, SurfaceKind.BODY)),
        mod("solar-a1", "Солнечная панель", true, boxFaces(P3(-2.4, 0.0, 1.6), 1.4, 1.0, 0.06, SurfaceKind.PANEL)),
        mod("solar-a2", "Солнечная панель", true, boxFaces(P3(-2.4, 0.0, -1.6), 1.4, 1.0, 0.06, SurfaceKind.PANEL)),
        mod("solar-b1", "Солнечная панель", true, boxFaces(P3(2.4, 0.0, 1.6), 1.4, 1.0, 0.06, SurfaceKind.PANEL)),
        mod("solar-b2", "Солнечная панель", true, boxFaces(P3(2.4, 0.0, -1.6), 1.4, 1.0, 0.06, SurfaceKind.PANEL)),
        mod("radiator-a", "Радиатор", true, boxFaces(P3(-1.4, 0.3, 1.4), 1.0, 0.6, 0.05, SurfaceKind.PANEL)),
        mod("radiator-b", "Радиатор", true, boxFaces(P3(1.4, 0.3, -1.4), 1.0, 0.6, 0.05, SurfaceKind.PANEL)),
        mod("arm", "Манипулятор", true, cylAlongY(P3(-1.4, -0.6, 0.4), 0.06, 1.0, SurfaceKind.BODY)),
        mod("dock-a", "Стыковочный узел", true, cylAlongZ(P3(0.0, 0.6, 1.4), 0.18, 0.4, SurfaceKind.BODY)),
        mod("dock-b", "Стыковочный узел", true, cylAlongZ(P3(0.0, 0.6, -1.4), 0.18, 0.4, SurfaceKind.BODY)),
    )
    override fun optionalPool(): List<Module3> = listOf(
        mod("ship-a", "Пристыкованный корабль", false, boxFaces(P3(-0.4, 1.2, 0.0), 0.5, 0.7, 0.5, SurfaceKind.BODY)),
        mod("ship-b", "Пристыкованный корабль", false, boxFaces(P3(0.4, 1.2, 0.0), 0.5, 0.7, 0.5, SurfaceKind.BODY)),
        mod("ship-c", "Пристыкованный корабль", false, boxFaces(P3(0.0, 1.3, 0.5), 0.4, 0.6, 0.4, SurfaceKind.BODY)),
    )
}

// --- Регистр: тип → построитель (без if/switch по типу) ---

object SatelliteModelRegistry {
    private val builders: Map<SpaceObjectType, SatelliteModelBuilder> = mapOf(
        SpaceObjectType.STARLINK to StarlinkBuilder,
        SpaceObjectType.ONEWEB to OnewebBuilder,
        SpaceObjectType.GNSS to GnssBuilder,
        SpaceObjectType.WEATHER to WeatherBuilder,
        SpaceObjectType.GEO to GeoBuilder,
        SpaceObjectType.OTHER_SAT to OtherSatBuilder,
        SpaceObjectType.STATION to StationBuilder,
    )

    /** Строит модель типа по id/имени. Известные станции — фиксированный пресет (без seed). */
    fun build(type: SpaceObjectType, id: String, name: String): SatelliteModel3 {
        if (type == SpaceObjectType.STATION) {
            knownStation(name)?.let { return it }
        }
        val builder = builders[type] ?: OtherSatBuilder
        val rng = DeterministicRng(type.name + ":" + id)
        val optional = pickOptional(builder.optionalPool(), rng)
        return SatelliteModel3(type, builder.mandatory() + optional)
    }

    /** 2–4 опциональных модуля из пула, детерминированная выборка + вариация по seed. */
    private fun pickOptional(pool: List<Module3>, rng: DeterministicRng): List<Module3> {
        if (pool.isEmpty()) return emptyList()
        val count = (rng.nextInt(3) + 2).coerceAtMost(pool.size)
        return rng.shuffled(pool).take(count).map { jitterModule(it, rng) }
    }

    /** Вариация модуля: ±10% размер, поворот, сдвиг — детерминированно от seed. */
    private fun jitterModule(m: Module3, rng: DeterministicRng): Module3 {
        val s = rng.uniform(0.9, 1.1)
        val dyaw = rng.uniform(-0.4, 0.4)
        val off = P3(rng.uniform(-0.1, 0.1), rng.uniform(-0.1, 0.1), rng.uniform(-0.1, 0.1))
        val pts = m.faces.flatMap { listOf(it.a, it.b, it.c) }
        val n = pts.size
        val c = if (n == 0) P3(0.0, 0.0, 0.0)
        else P3(pts.sumOf { it.x } / n, pts.sumOf { it.y } / n, pts.sumOf { it.z } / n)
        val faces = m.faces.map { f ->
            fun t(p: P3) = c + ((p - c) * s).rotY(dyaw) + off
            Face3(t(f.a), t(f.b), t(f.c), f.kind)
        }
        return m.copy(faces = faces)
    }

    private fun DeterministicRng.shuffled(items: List<Module3>): List<Module3> {
        val arr = items.toMutableList()
        for (i in arr.size - 1 downTo 1) {
            val j = nextInt(i + 1)
            val t = arr[i]; arr[i] = arr[j]; arr[j] = t
        }
        return arr
    }
}

// --- Известные станции: фиксированные ручные пресеты (узнаваемый силуэт, без seed) ---

private fun knownStation(name: String): SatelliteModel3? {
    val n = name.uppercase()
    return when {
        n.contains("ISS") || n.contains("МКС") -> issPreset()
        n.contains("TIANHE") || n.contains("ТЯНЬГУН") || n.contains("ТЯНЬХЭ") -> tianhePreset()
        n.contains("ZARYA") || n.contains("ЗАРЯ") -> zaryaPreset()
        else -> null
    }
}

private fun issPreset(): SatelliteModel3 = SatelliteModel3(
    type = SpaceObjectType.STATION,
    modules = listOf(
        mod("truss", "Ферма", true, boxFaces(P3(0.0, 0.0, 0.0), 8.0, 0.4, 0.4, SurfaceKind.BODY)),
        mod("core", "Жилой модуль", true, cylAlongX(P3(0.0, 0.6, 0.0), 0.55, 3.2, SurfaceKind.BODY)),
        mod("node-a", "Узловой модуль", true, boxFaces(P3(-1.6, 0.6, 0.0), 0.8, 0.8, 0.8, SurfaceKind.BODY)),
        mod("node-b", "Узловой модуль", true, boxFaces(P3(1.6, 0.6, 0.0), 0.8, 0.8, 0.8, SurfaceKind.BODY)),
        mod("solar-a1", "Солнечная панель", true, boxFaces(P3(-3.2, 0.0, 2.2), 1.6, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("solar-a2", "Солнечная панель", true, boxFaces(P3(-3.2, 0.0, -2.2), 1.6, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("solar-b1", "Солнечная панель", true, boxFaces(P3(3.2, 0.0, 2.2), 1.6, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("solar-b2", "Солнечная панель", true, boxFaces(P3(3.2, 0.0, -2.2), 1.6, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("radiator-a", "Радиатор", true, boxFaces(P3(-2.0, 0.3, 2.0), 1.2, 0.7, 0.05, SurfaceKind.PANEL)),
        mod("radiator-b", "Радиатор", true, boxFaces(P3(2.0, 0.3, -2.0), 1.2, 0.7, 0.05, SurfaceKind.PANEL)),
        mod("arm", "Манипулятор", true, cylAlongY(P3(-1.9, -0.6, 0.5), 0.06, 1.1, SurfaceKind.BODY)),
        mod("dock-a", "Стыковочный узел", true, cylAlongZ(P3(0.0, 0.6, 1.8), 0.2, 0.5, SurfaceKind.BODY)),
        mod("dock-b", "Стыковочный узел", true, cylAlongZ(P3(0.0, 0.6, -1.8), 0.2, 0.5, SurfaceKind.BODY)),
        mod("ship-1", "Пристыкованный корабль", true, boxFaces(P3(-0.6, 1.2, 0.0), 0.5, 0.7, 0.5, SurfaceKind.BODY)),
        mod("ship-2", "Пристыкованный корабль", true, boxFaces(P3(0.6, 1.2, 0.0), 0.5, 0.7, 0.5, SurfaceKind.BODY)),
    ),
)

private fun tianhePreset(): SatelliteModel3 = SatelliteModel3(
    type = SpaceObjectType.STATION,
    modules = listOf(
        mod("core", "Жилой модуль", true, cylAlongX(P3(0.0, 0.0, 0.0), 0.7, 3.6, SurfaceKind.BODY)),
        mod("lab-a", "Лабораторный модуль", true, cylAlongY(P3(-1.4, 0.0, 0.0), 0.5, 1.4, SurfaceKind.BODY)),
        mod("lab-b", "Лабораторный модуль", true, cylAlongY(P3(1.4, 0.0, 0.0), 0.5, 1.4, SurfaceKind.BODY)),
        mod("solar-a1", "Солнечная панель", true, boxFaces(P3(-2.6, 0.0, 2.0), 1.4, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("solar-a2", "Солнечная панель", true, boxFaces(P3(-2.6, 0.0, -2.0), 1.4, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("solar-b1", "Солнечная панель", true, boxFaces(P3(2.6, 0.0, 2.0), 1.4, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("solar-b2", "Солнечная панель", true, boxFaces(P3(2.6, 0.0, -2.0), 1.4, 1.2, 0.06, SurfaceKind.PANEL)),
        mod("radiator-a", "Радиатор", true, boxFaces(P3(-1.4, 0.4, 1.6), 1.0, 0.6, 0.05, SurfaceKind.PANEL)),
        mod("radiator-b", "Радиатор", true, boxFaces(P3(1.4, 0.4, -1.6), 1.0, 0.6, 0.05, SurfaceKind.PANEL)),
        mod("arm", "Манипулятор", true, cylAlongY(P3(0.0, -0.9, 1.0), 0.06, 1.0, SurfaceKind.BODY)),
        mod("dock-a", "Стыковочный узел", true, cylAlongZ(P3(-2.2, 0.0, 0.0), 0.2, 0.5, SurfaceKind.BODY)),
        mod("dock-b", "Стыковочный узел", true, cylAlongZ(P3(2.2, 0.0, 0.0), 0.2, 0.5, SurfaceKind.BODY)),
        mod("ship-1", "Пристыкованный корабль", true, boxFaces(P3(-3.0, 0.0, 0.0), 0.5, 0.7, 0.5, SurfaceKind.BODY)),
    ),
)

private fun zaryaPreset(): SatelliteModel3 = SatelliteModel3(
    type = SpaceObjectType.STATION,
    modules = listOf(
        mod("core", "Жилой модуль", true, cylAlongX(P3(0.0, 0.0, 0.0), 0.6, 2.6, SurfaceKind.BODY)),
        mod("node", "Узловой модуль", true, boxFaces(P3(-1.3, 0.0, 0.0), 0.7, 0.7, 0.7, SurfaceKind.BODY)),
        mod("solar-a", "Солнечная панель", true, boxFaces(P3(0.8, 0.0, 1.6), 1.2, 1.0, 0.06, SurfaceKind.PANEL)),
        mod("solar-b", "Солнечная панель", true, boxFaces(P3(0.8, 0.0, -1.6), 1.2, 1.0, 0.06, SurfaceKind.PANEL)),
        mod("radiator", "Радиатор", true, boxFaces(P3(-0.4, 0.3, 1.3), 0.9, 0.6, 0.05, SurfaceKind.PANEL)),
        mod("dock-a", "Стыковочный узел", true, cylAlongZ(P3(1.4, 0.0, 0.0), 0.2, 0.5, SurfaceKind.BODY)),
        mod("dock-b", "Стыковочный узел", true, cylAlongZ(P3(-1.4, 0.0, 0.0), 0.2, 0.5, SurfaceKind.BODY)),
    ),
)
