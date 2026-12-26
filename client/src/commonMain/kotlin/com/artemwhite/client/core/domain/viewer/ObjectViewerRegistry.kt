package com.artemwhite.client.core.domain.viewer

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.satellite3d.DeterministicRng
import com.artemwhite.client.core.domain.satellite3d.P3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/**
 * Построители процедурных сцен по категории объекта (§9.2). Один построитель на тип; типы не
 * знают друг о друге, регистр выбирает построитель по [ObjectCategory] без if/switch по типу.
 * Детерминированная генерация от seed «категория:id»: один и тот же объект даёт одинаковую
 * сцену в каждый заход.
 */

/** Построитель процедурной сцены одного типа. */
interface ObjectViewerBuilder {
    fun build(obj: SpaceObject): ObjectViewerModel
}

/** Регистр построителей: категория → построитель (ленивая карта). */
object ObjectViewerRegistry {
    private val builders: Map<ObjectCategory, ObjectViewerBuilder> by lazy {
        mapOf(
            ObjectCategory.EXOPLANET to ExoplanetBuilder,
            ObjectCategory.STAR to StarBuilder,
            ObjectCategory.PLANET to PlanetBuilder,
            ObjectCategory.MOON to MoonBuilder,
            ObjectCategory.NEBULA to NebulaBuilder,
            ObjectCategory.GALAXY to GalaxyBuilder,
            ObjectCategory.ASTEROID to AsteroidBuilder,
            ObjectCategory.COMET to CometBuilder,
        )
    }

    fun builderFor(category: ObjectCategory): ObjectViewerBuilder? = builders[category]

    /** Строит модель категории; для типов без построителя — нейтральная сцена (не ошибка). */
    fun build(obj: SpaceObject): ObjectViewerModel =
        builders[obj.category]?.build(obj) ?: NeutralModel()
}

// --- Построители (по одному на тип) ---

private object ExoplanetBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("exoplanet:" + obj.id)
        val noise = ValueNoise("exoplanet-relief:" + obj.id)
        val base = rng.uniform(0.9, 1.4)
        val amp = rng.uniform(0.10, 0.22)
        val mesh = buildSphere(26, 48) { lat, lon ->
            base * (1.0 + relief(lat, lon, noise, 2.6) * amp)
        }
        return BallModel(
            mesh = mesh,
            craters = emptyList(),
            rings = emptyList(),
            moons = emptyList(),
            distantStar = DistantStar(randomDirection(rng), rng.uniform(0.10, 0.16)),
            atmosphere = true,
            spinSpeed = spinSpeedFor(obj.orbitalElements?.periodDays),
        )
    }
}

private object StarBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("star:" + obj.id)
        val base = rng.uniform(0.9, 1.3)
        val prominenceCount = rng.nextInt(4) + 2
        val prominences = ArrayList<Prominence>(prominenceCount)
        repeat(prominenceCount) {
            prominences.add(
                Prominence(
                    angle = rng.uniform(0.0, 2.0 * PI),
                    arcRadius = base * rng.uniform(1.05, 1.28),
                    height = base * rng.uniform(0.16, 0.45),
                    thickness = base * rng.uniform(0.03, 0.08),
                ),
            )
        }
        return StarModel(
            baseRadius = base,
            surfaceSeed = "star-surface:" + obj.id,
            prominences = prominences,
            coronaStrength = rng.uniform(0.5, 0.9),
            colorSeed = rng.nextDouble(),
            spinSpeed = spinSpeedFor(obj.orbitalElements?.periodDays),
        )
    }
}

private object PlanetBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("planet:" + obj.id)
        val noise = ValueNoise("planet-relief:" + obj.id)
        val gasGiant = rng.nextDouble() < GAS_GIANT_CHANCE
        val base = rng.uniform(0.9, 1.5)
        val bandFreq = rng.uniform(4.0, 8.0)
        val bandPhase = rng.uniform(0.0, 2.0 * PI)
        val rockAmp = rng.uniform(0.10, 0.20)
        val craters = if (gasGiant) emptyList() else genCraters(rng, rng.nextInt(6) + 4)
        val rings = if (gasGiant) genRings(rng, base) else emptyList()
        val mesh = buildSphere(26, 48) { lat, lon ->
            if (gasGiant) {
                base * (1.0 + 0.07 * sin(lat * bandFreq + bandPhase) + relief(lat, lon, noise, 2.0) * 0.04)
            } else {
                var v = base * (1.0 + relief(lat, lon, noise, 2.4) * rockAmp)
                for (c in craters) v += craterDip(lat, lon, c)
                maxOf(v, base * 0.6)
            }
        }
        return BallModel(
            mesh = mesh,
            craters = craters,
            rings = rings,
            moons = emptyList(),
            distantStar = null,
            atmosphere = true,
            spinSpeed = spinSpeedFor(obj.orbitalElements?.periodDays),
        )
    }
}

private object MoonBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("moon:" + obj.id)
        val noise = ValueNoise("moon-relief:" + obj.id)
        val base = rng.uniform(0.7, 1.1)
        val amp = rng.uniform(0.08, 0.16)
        val craters = genCraters(rng, rng.nextInt(8) + 6)
        val moonCount = rng.nextInt(3) + 1
        val moons = ArrayList<MoonOrbiter>(moonCount)
        repeat(moonCount) {
            moons.add(
                MoonOrbiter(
                    orbitRadius = base * rng.uniform(2.0, 3.2),
                    radius = base * rng.uniform(0.06, 0.16),
                    phase = rng.uniform(0.0, 2.0 * PI),
                    speed = rng.uniform(0.4, 1.2),
                    tilt = rng.uniform(-0.5, 0.5),
                ),
            )
        }
        val mesh = buildSphere(24, 44) { lat, lon ->
            var v = base * (1.0 + relief(lat, lon, noise, 2.4) * amp)
            for (c in craters) v += craterDip(lat, lon, c)
            maxOf(v, base * 0.6)
        }
        return BallModel(
            mesh = mesh,
            craters = craters,
            rings = emptyList(),
            moons = moons,
            distantStar = null,
            atmosphere = true,
            spinSpeed = spinSpeedFor(obj.orbitalElements?.periodDays),
        )
    }
}

private object NebulaBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("nebula:" + obj.id)
        val extent = rng.uniform(1.5, 2.1)
        val coreRadius = rng.uniform(0.15, 0.32)
        val count = rng.nextInt(300) + 400
        val particles = ArrayList<Particle>(count)
        repeat(count) {
            val dir = randomDirection(rng)
            val r = extent * rng.nextDouble().pow(0.55)
            val coreFalloff = 1.0 - r / extent
            particles.add(
                Particle(
                    pos = dir * r,
                    size = rng.uniform(0.02, 0.10),
                    alpha = rng.uniform(0.12, 0.5) + 0.4 * coreFalloff,
                    intensity = coreFalloff + rng.uniform(0.0, 0.25),
                ),
            )
        }
        return NebulaModel(particles, coreRadius, extent)
    }
}

private object GalaxyBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("galaxy:" + obj.id)
        val spiral = rng.nextDouble() < SPIRAL_CHANCE
        val armCount = rng.nextInt(3) + 2
        val extent = rng.uniform(2.0, 2.8)
        val coreRadius = rng.uniform(0.16, 0.32)
        val pointCount = rng.nextInt(8000) + 16000
        val points = ArrayList<GalaxyPoint>(pointCount)
        if (spiral) {
            val twist = rng.uniform(2.5, 4.0)
            val armWidth = rng.uniform(0.25, 0.45)
            val thickness = rng.uniform(0.06, 0.16)
            val scale = rng.uniform(0.4, 0.8)
            repeat(pointCount) {
                val r = extent * rng.nextDouble().pow(1.5)
                val arm = rng.nextInt(armCount)
                val baseAngle = arm * (2.0 * PI / armCount) + twist * ln(maxOf(r / scale, 1e-6) + 1.0)
                val spread = gauss(rng) * armWidth * (0.4 + 0.6 * (r / extent))
                val angle = baseAngle + spread
                val x = r * cos(angle)
                val z = r * sin(angle)
                val y = gauss(rng) * thickness * (1.0 - 0.4 * (r / extent))
                val brightness = (coreBrightness(r, coreRadius) + armBrightness(r, angle, armCount, twist, scale, armWidth) * 0.6).coerceIn(0.0, 1.0)
                points.add(GalaxyPoint(P3(x, y, z), brightness))
            }
        } else {
            val oblateness = rng.uniform(0.5, 0.8)
            val axialTilt = rng.uniform(-0.5, 0.5)
            repeat(pointCount) {
                val r = extent * rng.nextDouble().pow(1.4)
                val dir = randomDirection(rng)
                val x = dir.x * r
                val z = dir.z * r
                val y = dir.y * r * oblateness
                val pos = P3(x, y, z).rotX(axialTilt)
                points.add(GalaxyPoint(pos, coreBrightness(r, coreRadius).coerceIn(0.0, 1.0)))
            }
        }
        return GalaxyModel(points, spiral, armCount, coreRadius, extent)
    }
}

private object AsteroidBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel =
        rockyBody(DeterministicRng("asteroid:" + obj.id), obj.id, "asteroid", obj.orbitalElements?.periodDays)
}

private object CometBuilder : ObjectViewerBuilder {
    override fun build(obj: SpaceObject): ObjectViewerModel {
        val rng = DeterministicRng("comet:" + obj.id)
        val body = rockyBody(rng, obj.id, "comet", obj.orbitalElements?.periodDays)
        val dir = randomDirection(rng)
        val length = body.maxRadius * rng.uniform(3.0, 4.5)
        val width = body.maxRadius * rng.uniform(0.22, 0.4)
        val particles = genTailParticles(rng, dir, length, width, 140)
        // Центрируем сцену между ядром и концом хвоста.
        val shift = dir * (length * 0.5)
        val shiftedBody = body.copy(mesh = shiftMesh(body.mesh, P3(-shift.x, -shift.y, -shift.z)))
        val shiftedTail = TailSpec(dir, length, width, particles.map { it - shift })
        val maxR = maxOf(
            shiftedBody.mesh.vertices.maxOfOrNull { it.length() } ?: 1.0,
            shiftedTail.particles.maxOfOrNull { it.length() } ?: 0.0,
        )
        return CometModel(shiftedBody, shiftedTail, maxR)
    }
}
