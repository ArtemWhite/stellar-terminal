package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.adapters.driving.ui.theme.HudGlass
import com.artemwhite.client.adapters.driving.ui.theme.SentrySunCore
import com.artemwhite.client.adapters.driving.ui.theme.SentrySunHalo
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.satellite3d.P3
import com.artemwhite.client.core.domain.viewer.BallModel
import com.artemwhite.client.core.domain.viewer.CometModel
import com.artemwhite.client.core.domain.viewer.DistantStar
import com.artemwhite.client.core.domain.viewer.GalaxyModel
import com.artemwhite.client.core.domain.viewer.MoonOrbiter
import com.artemwhite.client.core.domain.viewer.NebulaModel
import com.artemwhite.client.core.domain.viewer.ObjectViewerModel
import com.artemwhite.client.core.domain.viewer.Prominence
import com.artemwhite.client.core.domain.viewer.RingBand
import com.artemwhite.client.core.domain.viewer.RockyBodyModel
import com.artemwhite.client.core.domain.viewer.SphereMesh
import com.artemwhite.client.core.domain.viewer.StarModel
import com.artemwhite.client.core.domain.viewer.TailSpec
import com.artemwhite.client.core.domain.viewer.ValueNoise
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compose-рендеры процедурных сцен просмотрщика (§9.2). Один рендер на тип; регистр
 * [ObjectViewerRenderers] сопоставляет категорию с рендером без if/switch по типу. Жесты,
 * авто-вращение и сброс камеры вынесены в общий каркас [ViewerScene] (турнтейбл по образцу
 * [SatelliteModelViewer]); конкретный рендер получает готовую камеру и рисует модель.
 */

typealias ViewerRenderer = @Composable (ObjectViewerModel, Color, Modifier, Boolean) -> Unit

/** Регистр рендеров: категория → composable-рендер (без if/switch по типу). */
object ObjectViewerRenderers {
    private val renderers: Map<ObjectCategory, ViewerRenderer> by lazy {
        mapOf(
            ObjectCategory.EXOPLANET to { m, c, mod, it -> BallViewer(m as BallModel, c, mod, it) },
            ObjectCategory.STAR to { m, c, mod, it -> StarViewer(m as StarModel, c, mod, it) },
            ObjectCategory.PLANET to { m, c, mod, it -> BallViewer(m as BallModel, c, mod, it) },
            ObjectCategory.MOON to { m, c, mod, it -> BallViewer(m as BallModel, c, mod, it) },
            ObjectCategory.NEBULA to { m, c, mod, it -> NebulaViewer(m as NebulaModel, c, mod, it) },
            ObjectCategory.GALAXY to { m, c, mod, it -> GalaxyViewer(m as GalaxyModel, c, mod, it) },
            ObjectCategory.ASTEROID to { m, c, mod, it -> RockyViewer(m as RockyBodyModel, c, mod, it) },
            ObjectCategory.COMET to { m, c, mod, it -> CometViewer(m as CometModel, c, mod, it) },
        )
    }

    fun rendererFor(category: ObjectCategory): ViewerRenderer? = renderers[category]
}

// --- Параметры турнтейбла (константы, не литералы в отрисовке) ---

private const val AUTO_ROT_SPEED = 0.25f
private const val MIN_ZOOM = 0.5f
private const val MAX_ZOOM = 5.0f
private const val FIT_FRACTION = 0.78
private const val PITCH_LIMIT = 1.35f
private const val INITIAL_PITCH = 0.34f
private const val ZOOM_STEP = 0.02f
private const val ROTATE_STEP = 0.011f
private const val PROCEDURAL_TAG = "ПРОЦЕДУРНАЯ ВИЗУАЛИЗАЦИЯ"
private const val RING_SEGMENTS = 96
private const val ORBIT_SEGMENTS = 64
private const val NEBULA_BUCKETS = 6
private const val GALAXY_BUCKETS = 7

/** Параметры камеры, вычисленные для текущего кадра (внутренняя математика — Double). */
private data class SceneCamera(
    val yaw: Double,
    val pitch: Double,
    val zoom: Double,
    val clock: Float,
    val center: Offset,
    val unit: Double,
) {
    val scale: Double get() = unit * zoom
}

/** Спроецированная точка: экранная позиция + глубина (для painter's algorithm). */
private data class ProjectedPt(val point: Offset, val depth: Double)

/** Общий каркас: жесты, авто-вращение, свечение, тег и сброс. Рисует модель через [onDraw]. */
@Composable
private fun ViewerScene(
    accent: Color,
    maxRadius: Double,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onDraw: DrawScope.(SceneCamera) -> Unit,
) {
    val uiClock = remember { mutableFloatStateOf(0f) }
    val userYaw = remember { mutableFloatStateOf(0f) }
    val userPitch = remember { mutableFloatStateOf(INITIAL_PITCH) }
    val userZoom = remember { mutableFloatStateOf(1f) }
    val pan = remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                uiClock.floatValue += ((now - last) / 1_000_000_000f)
                last = now
            }
        }
    }

    val baseZoom = remember(maxRadius) { FIT_FRACTION / maxRadius }

    Box(modifier = modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(interactive) {
                    if (!interactive) return@pointerInput
                    val slopSq = viewConfiguration.touchSlop.toFloat().let { it * it }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var mode = 0 // 0 — не определено, 1 — поворот, 2 — сдвиг
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val ch = event.changes.firstOrNull()
                                val delta = ch?.scrollDelta?.y ?: 0f
                                if (delta != 0f) {
                                    userZoom.floatValue =
                                        (userZoom.floatValue * exp(-delta * ZOOM_STEP)).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                    ch?.consume()
                                }
                                continue
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.pressed) {
                                val total = change.position - down.position
                                if (total.x * total.x + total.y * total.y > slopSq) {
                                    if (mode == 0) mode = if (event.buttons.isSecondaryPressed) 2 else 1
                                    val d = change.position - change.previousPosition
                                    if (mode == 1) {
                                        userYaw.floatValue += d.x * ROTATE_STEP
                                        userPitch.floatValue =
                                            (userPitch.floatValue + d.y * ROTATE_STEP).coerceIn(-PITCH_LIMIT, PITCH_LIMIT)
                                    } else {
                                        pan.value += d
                                    }
                                    change.consume()
                                }
                            } else {
                                break
                            }
                        }
                    }
                },
        ) {
            val clock = uiClock.floatValue
            val yaw = (clock * AUTO_ROT_SPEED + userYaw.floatValue).toDouble()
            val pitch = userPitch.floatValue.toDouble()
            val unit = min(size.width, size.height).toDouble() / 2.0
            if (unit <= 0.0) return@Canvas
            val center = Offset(size.width / 2f + pan.value.x, size.height / 2f + pan.value.y)

            // Мягкое свечение в цвет типа позади сцены.
            drawCircle(accent.copy(alpha = 0.06f), radius = (unit * 1.5).toFloat(), center = center)
            drawCircle(accent.copy(alpha = 0.04f), radius = (unit * 1.05).toFloat(), center = center)

            onDraw(
                SceneCamera(
                    yaw = yaw,
                    pitch = pitch,
                    zoom = baseZoom * userZoom.floatValue.toDouble(),
                    clock = clock,
                    center = center,
                    unit = unit,
                ),
            )
        }

        ViewerTag(PROCEDURAL_TAG, accent, Modifier.align(Alignment.TopStart).padding(8.dp))

        if (interactive) {
            HudButton(
                text = "СБРОС",
                onClick = {
                    userYaw.floatValue = 0f
                    userPitch.floatValue = INITIAL_PITCH
                    userZoom.floatValue = 1f
                    pan.value = Offset.Zero
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                accent = accent,
            )
        }
    }
}

// --- Проекция ---

private fun project(p: P3, camera: SceneCamera): ProjectedPt {
    val r = p.rotY(camera.yaw).rotX(camera.pitch)
    val sx = camera.center.x + (r.x * camera.scale).toFloat()
    val sy = camera.center.y - (r.y * camera.scale).toFloat()
    return ProjectedPt(Offset(sx, sy), r.z)
}

private fun unit3(x: Double, y: Double, z: Double): P3 {
    val len = sqrt(x * x + y * y + z * z)
    if (len < 1e-9) return P3(0.0, 0.0, 1.0)
    return P3(x / len, y / len, z / len)
}

private fun faceNormal(a: P3, b: P3, c: P3): P3 {
    val ux = b.x - a.x; val uy = b.y - a.y; val uz = b.z - a.z
    val vx = c.x - a.x; val vy = c.y - a.y; val vz = c.z - a.z
    return unit3(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)
}

private fun shadeColor(base: Color, shade: Double): Color {
    val s = shade.toFloat()
    return Color(base.red * s, base.green * s, base.blue * s, base.alpha)
}

// --- Сетка с рельефом (общая для шаров и неправильных тел) ---

private data class ShadedFace(
    val a: Offset,
    val b: Offset,
    val c: Offset,
    val depth: Double,
    val fill: Color,
)

private fun DrawScope.drawReliefMesh(mesh: SphereMesh, camera: SceneCamera, accent: Color, spinSpeed: Double = 0.0) {
    val light = unit3(0.4, 0.6, 0.7)
    val yaw = camera.yaw + spinSpeed * camera.clock
    val n = mesh.vertices.size
    val rotated = ArrayList<P3>(n)
    val proj = ArrayList<ProjectedPt>(n)
    for (v in mesh.vertices) {
        val r = v.rotY(yaw).rotX(camera.pitch)
        rotated.add(r)
        proj.add(
            ProjectedPt(
                Offset(camera.center.x + (r.x * camera.scale).toFloat(), camera.center.y - (r.y * camera.scale).toFloat()),
                r.z,
            ),
        )
    }
    val faces = ArrayList<ShadedFace>(mesh.faces.size)
    for (f in mesh.faces) {
        val pa = rotated[f.a]; val pb = rotated[f.b]; val pc = rotated[f.c]
        val normal = faceNormal(pa, pb, pc)
        val lambert = (normal.x * light.x + normal.y * light.y + normal.z * light.z).coerceIn(0.0, 1.0)
        val depth = (proj[f.a].depth + proj[f.b].depth + proj[f.c].depth) / 3.0
        faces.add(ShadedFace(proj[f.a].point, proj[f.b].point, proj[f.c].point, depth, shadeColor(accent, 0.18 + 0.82 * lambert)))
    }
    faces.sortBy { it.depth }
    for (s in faces) {
        val path = Path().apply {
            moveTo(s.a.x, s.a.y)
            lineTo(s.b.x, s.b.y)
            lineTo(s.c.x, s.c.y)
            close()
        }
        drawPath(path, s.fill)
    }
}

// --- Шары (экзопланета / планета / луна) ---

@Composable
private fun BallViewer(model: BallModel, accent: Color, modifier: Modifier, interactive: Boolean) {
    ViewerScene(accent, model.maxRadius, modifier, interactive) { camera ->
        drawBall(model, accent, camera)
    }
}

private fun DrawScope.drawBall(model: BallModel, accent: Color, camera: SceneCamera) {
    model.distantStar?.let { drawDistantStar(it, camera) }
    for (m in model.moons) drawOrbit(m, camera, accent)
    if (model.rings.isNotEmpty()) drawRings(model.rings, camera, accent, front = false)
    for (m in model.moons) drawMoon(m, camera, accent, front = false)
    drawReliefMesh(model.mesh, camera, accent, model.spinSpeed)
    if (model.atmosphere) drawAtmosphere(model.mesh.maxRadius, camera, accent)
    if (model.rings.isNotEmpty()) drawRings(model.rings, camera, accent, front = true)
    for (m in model.moons) drawMoon(m, camera, accent, front = true)
}

private fun DrawScope.drawDistantStar(star: DistantStar, camera: SceneCamera) {
    val r = star.direction.rotY(camera.yaw).rotX(camera.pitch)
    val pos = Offset(
        camera.center.x + (r.x * camera.unit * 0.85).toFloat(),
        camera.center.y - (r.y * camera.unit * 0.85).toFloat(),
    )
    val rr = (star.radius * camera.scale).coerceAtLeast(3.0).toFloat()
    drawCircle(SentrySunHalo.copy(alpha = 0.25f), radius = rr * 3.2f, center = pos)
    drawCircle(SentrySunHalo.copy(alpha = 0.45f), radius = rr * 1.6f, center = pos)
    drawCircle(SentrySunCore, radius = rr, center = pos)
}

private fun DrawScope.drawAtmosphere(radius: Double, camera: SceneCamera, accent: Color) {
    val r = (radius * 1.04 * camera.scale).toFloat()
    if (r <= 0f) return
    drawCircle(accent.copy(alpha = 0.28f), radius = r, center = camera.center, style = Stroke(width = 2f))
    drawCircle(accent.copy(alpha = 0.10f), radius = r * 1.10f, center = camera.center, style = Stroke(width = 4f))
}

private fun DrawScope.drawRings(rings: List<RingBand>, camera: SceneCamera, accent: Color, front: Boolean) {
    for (band in rings) {
        drawRingEdge(band.outer, camera, accent, band.alpha, front)
        drawRingEdge(band.inner, camera, accent, band.alpha * 0.7, front)
    }
}

private fun DrawScope.drawRingEdge(radius: Double, camera: SceneCamera, accent: Color, alpha: Double, front: Boolean) {
    // Ближняя половина (depth >= 0) рисуется после тела, дальняя (depth < 0) — до тела.
    val nearPath = Path()
    val farPath = Path()
    var nearStarted = false
    var farStarted = false
    for (i in 0 until RING_SEGMENTS) {
        val a = 2.0 * PI * i / RING_SEGMENTS
        val pr = project(P3(radius * cos(a), 0.0, radius * sin(a)), camera)
        if (pr.depth >= 0.0) {
            if (nearStarted) nearPath.lineTo(pr.point.x, pr.point.y)
            else { nearPath.moveTo(pr.point.x, pr.point.y); nearStarted = true }
        } else {
            if (farStarted) farPath.lineTo(pr.point.x, pr.point.y)
            else { farPath.moveTo(pr.point.x, pr.point.y); farStarted = true }
        }
    }
    val path = if (front) nearPath else farPath
    val a = ((alpha * 255.0).toInt().coerceIn(0, 255)) / 255f
    drawPath(path, accent.copy(alpha = a), style = Stroke(width = 1.5f))
}

private fun orbitPoint(moon: MoonOrbiter, angle: Double): P3 =
    P3(moon.orbitRadius * cos(angle), 0.0, moon.orbitRadius * sin(angle)).rotX(moon.tilt)

private fun DrawScope.drawOrbit(moon: MoonOrbiter, camera: SceneCamera, accent: Color) {
    val path = Path()
    for (i in 0 until ORBIT_SEGMENTS) {
        val a = 2.0 * PI * i / ORBIT_SEGMENTS
        val pr = project(orbitPoint(moon, a), camera)
        if (i == 0) path.moveTo(pr.point.x, pr.point.y) else path.lineTo(pr.point.x, pr.point.y)
    }
    path.close()
    drawPath(path, accent.copy(alpha = 0.18f), style = Stroke(width = 1f))
}

private fun DrawScope.drawMoon(moon: MoonOrbiter, camera: SceneCamera, accent: Color, front: Boolean) {
    val angle = moon.phase + moon.speed * camera.clock
    val pr = project(orbitPoint(moon, angle), camera)
    val near = pr.depth >= 0.0
    if (near != front) return
    val r = (moon.radius * camera.scale).coerceAtLeast(1.5).toFloat()
    drawCircle(accent.copy(alpha = 0.9f), radius = r, center = pr.point)
}

// --- Неправильное тело (астероид) ---

@Composable
private fun RockyViewer(model: RockyBodyModel, accent: Color, modifier: Modifier, interactive: Boolean) {
    ViewerScene(accent, model.maxRadius, modifier, interactive) { camera ->
        drawReliefMesh(model.mesh, camera, accent, model.spinSpeed)
    }
}

// --- Комета ---

@Composable
private fun CometViewer(model: CometModel, accent: Color, modifier: Modifier, interactive: Boolean) {
    ViewerScene(accent, model.maxRadius, modifier, interactive) { camera ->
        drawCometTail(model.tail, camera, accent)
        drawReliefMesh(model.body.mesh, camera, accent, model.body.spinSpeed)
    }
}

private fun DrawScope.drawCometTail(tail: TailSpec, camera: SceneCamera, accent: Color) {
    val scale = (camera.unit * camera.scale).toFloat()
    for (p in tail.particles) {
        val pr = project(p, camera)
        val frac = ((pr.point - camera.center).getDistance() / scale).coerceIn(0f, 1f)
        val alpha = (0.45f * (1f - frac)).coerceIn(0.02f, 0.45f)
        drawCircle(accent.copy(alpha = alpha), radius = 2.2f, center = pr.point)
    }
}

// --- Звезда ---

@Composable
private fun StarViewer(model: StarModel, accent: Color, modifier: Modifier, interactive: Boolean) {
    ViewerScene(accent, model.maxRadius, modifier, interactive) { camera ->
        drawStar(model, accent, camera)
    }
}

private fun DrawScope.drawStar(model: StarModel, accent: Color, camera: SceneCamera) {
    val center = camera.center
    val baseR = (model.baseRadius * camera.scale).toFloat()
    if (baseR <= 0f) return
    val surface = proceduralStarColor(accent, model.colorSeed)
    val spin = model.spinSpeed * camera.clock

    // Корона: слои свечения.
    val corona = baseR * model.coronaStrength.toFloat() * 3.0f
    for (i in 4 downTo 1) {
        val f = i / 4f
        drawCircle(surface.copy(alpha = 0.05f * f), radius = baseR * 1.1f + corona * (1f - f), center = center)
    }

    // Кипящая поверхность: дрожащий контур по value-noise.
    val noise = ValueNoise(model.surfaceSeed)
    val segments = 72
    val t = camera.clock.toDouble()
    val path = Path()
    for (i in 0 until segments) {
        val a = 2.0 * PI * i / segments
        val wobble = 0.06 * noise.fbm2D(cos(a + spin) * 3.0 + t * 0.6, sin(a + spin) * 3.0, octaves = 3)
        val r = baseR * (1f + wobble.toFloat())
        val ca = cos(a).toFloat()
        val sa = sin(a).toFloat()
        val px = center.x + ca * r
        val py = center.y + sa * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, surface)

    // Протуберанцы: короткие дуги над поверхностью.
    for (pr in model.prominences) drawProminence(pr, center, camera, spin, surface)
}

private fun proceduralStarColor(accent: Color, colorSeed: Double): Color {
    val target = if (colorSeed < 0.5) Color(0xFFFFF2E0) else Color(0xFFFF7A3C)
    return lerp(accent, target, (colorSeed * 0.55).toFloat().coerceIn(0f, 1f))
}

private fun DrawScope.drawProminence(pr: Prominence, center: Offset, camera: SceneCamera, spin: Double, color: Color) {
    val angle = pr.angle + spin
    val arcR = (pr.arcRadius * camera.scale).toFloat()
    val height = (pr.height * camera.scale).toFloat()
    val a1 = angle - 0.18
    val a2 = angle + 0.18
    val baseX1 = center.x + cos(a1).toFloat() * arcR
    val baseY1 = center.y + sin(a1).toFloat() * arcR
    val baseX2 = center.x + cos(a2).toFloat() * arcR
    val baseY2 = center.y + sin(a2).toFloat() * arcR
    val path = Path().apply {
        moveTo(baseX1, baseY1)
        quadraticBezierTo(
            center.x + cos(angle).toFloat() * (arcR + height * 1.6f),
            center.y + sin(angle).toFloat() * (arcR + height * 1.6f),
            baseX2, baseY2,
        )
        quadraticBezierTo(
            center.x + cos(angle).toFloat() * (arcR - height * 0.2f),
            center.y + sin(angle).toFloat() * (arcR - height * 0.2f),
            baseX1, baseY1,
        )
        close()
    }
    drawPath(path, color.copy(alpha = 0.55f))
}

// --- Туманность ---

@Composable
private fun NebulaViewer(model: NebulaModel, accent: Color, modifier: Modifier, interactive: Boolean) {
    ViewerScene(accent, model.maxRadius, modifier, interactive) { camera ->
        drawNebula(model, accent, camera)
    }
}

private fun DrawScope.drawNebula(model: NebulaModel, accent: Color, camera: SceneCamera) {
    val coreR = (model.coreRadius * camera.scale).toFloat()
    for (i in 4 downTo 1) {
        val f = i / 4f
        drawCircle(accent.copy(alpha = 0.06f * f), radius = coreR * (2.5f - f * 1.5f), center = camera.center)
    }
    val buckets = Array(NEBULA_BUCKETS) { ArrayList<Offset>(model.particles.size / NEBULA_BUCKETS + 16) }
    for (p in model.particles) {
        val pr = project(p.pos, camera)
        val idx = (p.intensity.coerceIn(0.0, 1.0) * (NEBULA_BUCKETS - 1)).toInt()
        buckets[idx].add(pr.point)
    }
    for (b in 0 until NEBULA_BUCKETS) {
        if (buckets[b].isEmpty()) continue
        val f = (b + 1).toFloat() / NEBULA_BUCKETS
        val size = 1.2f + 4.3f * f
        drawPoints(buckets[b], PointMode.Points, accent.copy(alpha = 0.08f + 0.12f * f), strokeWidth = size * 2.6f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
        drawPoints(buckets[b], PointMode.Points, accent.copy(alpha = 0.20f + 0.45f * f), strokeWidth = size, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
    }
}

// --- Галактика ---

@Composable
private fun GalaxyViewer(model: GalaxyModel, accent: Color, modifier: Modifier, interactive: Boolean) {
    ViewerScene(accent, model.maxRadius, modifier, interactive) { camera ->
        drawGalaxy(model, accent, camera)
    }
}

private fun DrawScope.drawGalaxy(model: GalaxyModel, accent: Color, camera: SceneCamera) {
    val coreR = (model.coreRadius * camera.scale).toFloat()
    for (i in 5 downTo 1) {
        val f = i / 5f
        drawCircle(accent.copy(alpha = 0.10f * f), radius = coreR * (3f - f * 2f), center = camera.center)
    }

    // Инлайн-поворот без промежуточных P3 — десятки тысяч точек на кадр.
    val ca = cos(camera.yaw); val sa = sin(camera.yaw)
    val cp = cos(camera.pitch); val sp = sin(camera.pitch)
    val sx = camera.center.x; val sy = camera.center.y
    val sc = camera.scale
    val buckets = Array(GALAXY_BUCKETS) { ArrayList<Offset>(model.points.size / GALAXY_BUCKETS + 16) }
    for (gp in model.points) {
        val p = gp.pos
        val x1 = p.x * ca + p.z * sa
        val z1 = -p.x * sa + p.z * ca
        val y2 = p.y * cp - z1 * sp
        val px = sx + (x1 * sc).toFloat()
        val py = sy - (y2 * sc).toFloat()
        val idx = (gp.brightness.coerceIn(0.0, 1.0) * (GALAXY_BUCKETS - 1)).toInt()
        buckets[idx].add(Offset(px, py))
    }
    for (b in 0 until GALAXY_BUCKETS) {
        if (buckets[b].isEmpty()) continue
        val f = (b + 1).toFloat() / GALAXY_BUCKETS
        val size = 1.0f + 3.0f * f
        drawPoints(buckets[b], PointMode.Points, accent.copy(alpha = 0.10f + 0.20f * f), strokeWidth = size * 2.2f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
        drawPoints(buckets[b], PointMode.Points, accent.copy(alpha = 0.25f + 0.65f * f), strokeWidth = size, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
    }
}

// --- Метка сцены ---

@Composable
private fun ViewerTag(text: String, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(HudGlass, RoundedCornerShape(3.dp))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text.uppercase(),
            color = accent,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            maxLines = 1,
            softWrap = false,
        )
    }
}
