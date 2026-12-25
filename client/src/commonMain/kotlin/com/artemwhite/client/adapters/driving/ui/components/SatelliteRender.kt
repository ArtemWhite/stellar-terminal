package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.GitSAmber
import com.artemwhite.client.adapters.driving.ui.theme.GitSBgDeep
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.TypeStation
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.spacemap.Camera
import com.artemwhite.client.core.domain.spacemap.EARTH_RADIUS
import com.artemwhite.client.core.domain.spacemap.Marker
import com.artemwhite.client.core.domain.spacemap.SATELLITE_BRIGHTNESS_BUCKETS
import com.artemwhite.client.core.domain.spacemap.SATELLITE_LIMB_DIM
import com.artemwhite.client.core.domain.spacemap.SATELLITE_OCCLUDED_DIM
import com.artemwhite.client.core.domain.spacemap.SATELLITE_RADIUS
import com.artemwhite.client.core.domain.spacemap.SatelliteOcclusion
import com.artemwhite.client.core.domain.spacemap.SatelliteOrbitSpec
import com.artemwhite.client.core.domain.spacemap.SpaceObjectIndex
import com.artemwhite.client.core.domain.spacemap.Vec3
import com.artemwhite.client.core.domain.spacemap.deterministicAngle
import com.artemwhite.client.core.domain.spacemap.project
import com.artemwhite.client.core.domain.spacemap.satelliteBrightnessBucket
import com.artemwhite.client.core.domain.spacemap.satelliteOcclusion
import com.artemwhite.client.core.domain.spacemap.satelliteOrbitPath3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// --- Размеры/прозрачности роя (батч-рендер точками-спрайтами). ---

/** Ширина ядра точки по корзине яркости [satelliteBrightnessBucket] (px). */
private val SATELLITE_CORE_SIZE = floatArrayOf(1.2f, 1.7f, 2.3f)

/** Непрозрачность ядра по корзине яркости. */
private val SATELLITE_CORE_ALPHA = floatArrayOf(0.5f, 0.75f, 1.0f)

/** Масштаб широкого тусклого аддитивного ореола относительно ядра. */
private const val SATELLITE_GLOW_SCALE = 3.4f

/** Непрозрачность ореола относительно ядра. */
private const val SATELLITE_GLOW_ALPHA = 0.30f

/** Доля точек роя, мерцающих (детерминированно по id, ~5%). */
private const val TWINKLE_FRACTION = 0.05

/** Порог числа орбит, выше которого линии начинают приглушаться. */
private const val ORBIT_DIM_START = 20

/**
 * Рисует спутники локальной карты Земли: аддитивный рой точек по типам + станции-ромбы
 * в рамке-прицеле. Принимает уже спроецированные маркеры [satellites] (kind == SATELLITE),
 * отфильтрованные `buildMarkers` по независимым настройкам типов; независимость типов
 * сохраняется — здесь только группируем по [SpaceObjectType].
 *
 * Рой — один `drawPoints` на (тип × корзина затенения × корзина яркости), а не на точку:
 * это один draw call / батч на группу. Ореол — второй более широкий тусклый проход.
 */
internal fun DrawScope.drawSatelliteSwarm(
    satellites: List<Marker>,
    camera: Camera,
    earth: Vec3,
    cx: Float,
    cy: Float,
    unit: Float,
    showLocalEarth: Boolean,
    pulse: Float,
    index: SpaceObjectIndex,
    filterStatus: ObjectStatus?,
    filterCategories: Set<ObjectCategory>,
    selectedId: String?,
    focusObjectId: String?,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val visible = satellites.filter {
        it.alpha > 0.02f && markerVisibleByFilter(it, index, filterStatus, filterCategories)
    }
    if (visible.isEmpty()) return

    val earthP = project(earth, camera)
    val earthDepth = earthP.depth
    // Радиус Земли в нормализованных экранных единицах (project умножает на zoom, не на unit).
    val earthScreenR = EARTH_RADIUS * camera.zoom

    // Батареи точек: [type][occlusion][brightness] -> экранные смещения.
    val buckets = Array(SpaceObjectType.entries.size) {
        Array(SatelliteOcclusion.entries.size) {
            Array(SATELLITE_BRIGHTNESS_BUCKETS) { mutableListOf<Offset>() }
        }
    }
    // Мерцающее подмножество (~5%, детерминированно по id) — один проход на тип.
    val twinklers = Array(SpaceObjectType.entries.size) { mutableListOf<Offset>() }
    val stations = ArrayList<Marker>(4)

    for (m in visible) {
        val type = m.spaceType ?: continue
        val px = cx + m.x.toFloat() * unit
        val py = cy - m.y.toFloat() * unit
        if (type == SpaceObjectType.STATION) {
            stations.add(m)
            continue
        }
        val occlusion = if (showLocalEarth) {
            val dx = m.x - earthP.x
            val dy = m.y - earthP.y
            satelliteOcclusion(m.depth, earthDepth, sqrt(dx * dx + dy * dy), earthScreenR)
        } else {
            SatelliteOcclusion.FRONT
        }
        val off = Offset(px, py)
        buckets[type.ordinal][occlusion.ordinal][satelliteBrightnessBucket(m.brightness)].add(off)
        if (m.objectId != null && deterministicAngle(m.objectId) < 2.0 * PI * TWINKLE_FRACTION) {
            twinklers[type.ordinal].add(off)
        }
    }

    drawSwarm(buckets, twinklers, showLocalEarth, pulse)

    // Станции — крупнее, поверх роя, с подписями и антиперекрытием.
    val stationBaseR = (SATELLITE_RADIUS.toFloat() * unit * min(camera.zoom, 1.0).toFloat()).coerceAtLeast(2f)
    val placedLabels = ArrayList<Offset>(stations.size)
    for (m in stations) {
        val px = cx + m.x.toFloat() * unit
        val py = cy - m.y.toFloat() * unit
        drawStationMarker(m, px, py, stationBaseR, pulse, selectedId, focusObjectId, textMeasurer, labelStyle, placedLabels)
    }
}

/** Двухслойный аддитивный рой: широкий тусклый ореол + узкое яркое ядро, по корзинам. */
private fun DrawScope.drawSwarm(
    buckets: Array<Array<Array<MutableList<Offset>>>>,
    twinklers: Array<MutableList<Offset>>,
    showLocalEarth: Boolean,
    pulse: Float,
) {
    for (type in SpaceObjectType.entries) {
        if (type == SpaceObjectType.STATION) continue
        val color = type.color()
        for (occ in SatelliteOcclusion.entries) {
            val occAlpha = if (showLocalEarth) {
                when (occ) {
                    SatelliteOcclusion.FRONT -> 1.0f
                    SatelliteOcclusion.LIMB -> SATELLITE_LIMB_DIM.toFloat()
                    SatelliteOcclusion.OCCLUDED -> SATELLITE_OCCLUDED_DIM.toFloat()
                }
            } else 1.0f
            if (occAlpha <= 0.02f) continue
            for (bucket in 0 until SATELLITE_BRIGHTNESS_BUCKETS) {
                val offsets = buckets[type.ordinal][occ.ordinal][bucket]
                if (offsets.isEmpty()) continue
                val size = SATELLITE_CORE_SIZE[bucket]
                val alpha = SATELLITE_CORE_ALPHA[bucket] * occAlpha
                drawPoints(
                    points = offsets,
                    pointMode = PointMode.Points,
                    color = color.copy(alpha = alpha * SATELLITE_GLOW_ALPHA),
                    strokeWidth = size * SATELLITE_GLOW_SCALE,
                    cap = StrokeCap.Round,
                    blendMode = BlendMode.Plus,
                )
                drawPoints(
                    points = offsets,
                    pointMode = PointMode.Points,
                    color = color.copy(alpha = alpha),
                    strokeWidth = size,
                    cap = StrokeCap.Round,
                    blendMode = BlendMode.Plus,
                )
            }
        }
        // Мерцающее подмножество — один доп. аддитивный проход на тип.
        val tw = twinklers[type.ordinal]
        if (tw.isNotEmpty()) {
            val twinkleAlpha = (0.20f + 0.35f * (0.5f + 0.5f * pulse)).coerceIn(0f, 1f)
            drawPoints(
                points = tw,
                pointMode = PointMode.Points,
                color = color.copy(alpha = twinkleAlpha),
                strokeWidth = SATELLITE_CORE_SIZE[2] * 1.5f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Plus,
            )
        }
    }
}

/** Станция (МКС/Тяньхэ/Заря): ромб в рамке-прицеле, пульсирующее кольцо, подпись. */
private fun DrawScope.drawStationMarker(
    m: Marker,
    px: Float,
    py: Float,
    baseR: Float,
    pulse: Float,
    selectedId: String?,
    focusObjectId: String?,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
    placedLabels: MutableList<Offset>,
) {
    val color = m.spaceType?.color() ?: TypeStation
    val a = m.alpha.toFloat().coerceIn(0f, 1f)
    val r = (baseR * 2.2f).coerceAtLeast(3f)

    drawCircle(color.copy(alpha = 0.16f * a), radius = r * 2.2f, center = Offset(px, py))
    drawCircle(
        color = color.copy(alpha = (0.5f + 0.3f * pulse) * a),
        radius = r * (1.5f + 0.3f * pulse),
        center = Offset(px, py),
        style = Stroke(1.dp.toPx()),
    )
    drawCornerBrackets(color.copy(alpha = a), Offset(px, py), r * 2.1f)
    drawDiamond(color.copy(alpha = a), Offset(px, py), r)

    if (m.objectId == selectedId || m.objectId == focusObjectId) {
        drawReticle(px, py, baseR * 1.4f, pulse)
    }

    if (m.label.isNotBlank() && a >= 0.4f) {
        val labelColor = if (m.objectId == selectedId || m.objectId == focusObjectId) EvaDanger else color
        val lx = px + r + 5f
        val ly = py - labelStyle.fontSize.value / 2f
        val center = Offset(lx, ly)
        val overlaps = placedLabels.any { (it - center).getDistance() < 18f }
        if (!overlaps && lx < size.width && ly < size.height) {
            placedLabels.add(center)
            drawText(textMeasurer, m.label, Offset(lx, ly), labelStyle.copy(color = labelColor.copy(alpha = a)))
        }
    }
}

/** Ромб (повёрнутый квадрат) — маркер станции. */
private fun DrawScope.drawDiamond(color: Color, center: Offset, r: Float) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r, center.y)
        close()
    }
    drawPath(p, color)
}

/** Угловые скобки рамки-прицела (вместо сплошного кольца). */
private fun DrawScope.drawCornerBrackets(color: Color, center: Offset, radius: Float) {
    val l = radius * 0.35f
    val w = 1.2.dp.toPx()
    // Левый верхний.
    drawLine(color, Offset(center.x - radius, center.y - radius), Offset(center.x - radius + l, center.y - radius), w)
    drawLine(color, Offset(center.x - radius, center.y - radius), Offset(center.x - radius, center.y - radius + l), w)
    // Правый верхний.
    drawLine(color, Offset(center.x + radius, center.y - radius), Offset(center.x + radius - l, center.y - radius), w)
    drawLine(color, Offset(center.x + radius, center.y - radius), Offset(center.x + radius, center.y - radius + l), w)
    // Левый нижний.
    drawLine(color, Offset(center.x - radius, center.y + radius), Offset(center.x - radius + l, center.y + radius), w)
    drawLine(color, Offset(center.x - radius, center.y + radius), Offset(center.x - radius, center.y + radius - l), w)
    // Правый нижний.
    drawLine(color, Offset(center.x + radius, center.y + radius), Offset(center.x + radius - l, center.y + radius), w)
    drawLine(color, Offset(center.x + radius, center.y + radius), Offset(center.x + radius, center.y + radius - l), w)
}

/**
 * Каркас локальной Земли: тёмное тело [GitSBgDeep], бирюзовая корона атмосферы, слабая
 * сетка широт/долгот и янтарные континенты реальными упрощёнными береговыми линиями.
 * Рисуются только точки передней полусферы (в ортографической проекции `rot.z < earthDepth`).
 */
internal fun DrawScope.drawLocalEarthWireframe(
    earth: Vec3,
    camera: Camera,
    coastlines: List<List<Vec3>>,
    cx: Float,
    cy: Float,
    unit: Float,
    reveal: Float = 1f,
) {
    val ep = project(earth, camera)
    val ex = cx + ep.x.toFloat() * unit
    val ey = cy - ep.y.toFloat() * unit
    val earthR = (EARTH_RADIUS * camera.zoom * unit).toFloat().coerceAtLeast(1f)
    val earthDepth = ep.depth

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(GitSCyan.copy(alpha = 0.30f * reveal), GitSCyan.copy(alpha = 0f)),
            center = Offset(ex, ey),
            radius = earthR * 2.6f,
        ),
        radius = earthR * 2.6f,
        center = Offset(ex, ey),
    )
    drawCircle(GitSBgDeep.copy(alpha = 0.94f * reveal), radius = earthR, center = Offset(ex, ey))

    val gridA = GitSAmber.copy(alpha = 0.10f * reveal)
    for (i in 1..3) {
        drawCircle(gridA, radius = earthR * i / 3f, center = Offset(ex, ey), style = Stroke(0.7.dp.toPx()))
    }
    drawLine(gridA, Offset(ex - earthR, ey), Offset(ex + earthR, ey), 0.7.dp.toPx())
    drawLine(gridA, Offset(ex, ey - earthR), Offset(ex, ey + earthR), 0.7.dp.toPx())

    if (coastlines.isEmpty()) return
    val coastColor = GitSAmber.copy(alpha = 0.9f * reveal)
    val coastWidth = 0.8.dp.toPx()

    // Базис поворота камеры постоянен на кадр — считаем один раз, чтобы не делать
    // trig-вызовы на каждую из ~5k точек береговых линий.
    val cyw = cos(camera.yaw)
    val syw = sin(camera.yaw)
    val cp = cos(camera.pitch)
    val sp = sin(camera.pitch)
    val ox = earth.x - camera.center.x
    val oy = earth.y - camera.center.y
    val oz = earth.z - camera.center.z
    val zoom = camera.zoom
    val rr = EARTH_RADIUS

    for (ring in coastlines) {
        if (ring.size < 2) continue
        var prevVisible = false
        var prevX = 0f
        var prevY = 0f
        for ((i, v) in ring.withIndex()) {
            // rel = (earth - center) + R*v, поворот без повторных trig-вызовов.
            val rx = ox + rr * v.x
            val ry = oy + rr * v.y
            val rz = oz + rr * v.z
            val x1 = rx * cyw - ry * syw
            val y1 = rx * syw + ry * cyw
            val y2 = y1 * cp - rz * sp
            val z2 = y1 * sp + rz * cp
            val px = cx + (x1 * zoom).toFloat() * unit
            val py = cy - (y2 * zoom).toFloat() * unit
            val visible = z2 < earthDepth
            if (i > 0 && visible && prevVisible) {
                drawLine(coastColor, Offset(prevX, prevY), Offset(px, py), coastWidth)
            }
            prevVisible = visible
            prevX = px
            prevY = py
        }
    }
}

/** Тонкая стальная/циановая сфера-кольцо оболочки орбит вместо старого оранжевого бублика. */
internal fun DrawScope.drawOrbitShell(
    earth: Vec3,
    radius: Double,
    camera: Camera,
    cx: Float,
    cy: Float,
    unit: Float,
    reveal: Float = 1f,
) {
    drawRing3(earth, radius, camera, GitSCyan, 0.18f * reveal, cx, cy, unit, 2.2.dp.toPx())
    drawRing3(earth, radius, camera, GitSCyan, 0.50f * reveal, cx, cy, unit, 0.8.dp.toPx())
}

/**
 * Полная орбита спутника: реальная — тонкая сплошная со свечением, SIM — пунктир.
 * [lineOpacity] уже умножен на автозатемнение [autoOrbitDim] и прозрачность настройки типа.
 */
internal fun DrawScope.drawSatelliteOrbit(
    spec: SatelliteOrbitSpec,
    earth: Vec3,
    camera: Camera,
    color: Color,
    lineOpacity: Float,
    alpha: Float,
    cx: Float,
    cy: Float,
    unit: Float,
) {
    val pts = satelliteOrbitPath3(spec, earth)
    if (spec.simulated) {
        drawOrbitPolyline(pts, camera, color, 0.20f * alpha * lineOpacity, 0.8.dp.toPx(), cx, cy, unit, dashed = true)
    } else {
        drawOrbitPolyline(pts, camera, color, 0.10f * alpha * lineOpacity, 2.2.dp.toPx(), cx, cy, unit, dashed = false)
        drawOrbitPolyline(pts, camera, color, 0.62f * alpha * lineOpacity, 0.8.dp.toPx(), cx, cy, unit, dashed = false)
    }
}

/** Ломаная орбиты: [dashed] — пунктир через PathEffect, иначе сплошные сегменты. */
private fun DrawScope.drawOrbitPolyline(
    pts: List<Vec3>,
    camera: Camera,
    color: Color,
    alpha: Float,
    width: Float,
    cx: Float,
    cy: Float,
    unit: Float,
    dashed: Boolean,
) {
    if (pts.size < 2) return
    if (dashed) {
        val path = Path()
        for ((i, p) in pts.withIndex()) {
            val np = project(p, camera)
            val x = cx + np.x.toFloat() * unit
            val y = cy - np.y.toFloat() * unit
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path = path,
            color = color.copy(alpha = alpha),
            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))),
        )
    } else {
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val na = project(a, camera)
            val nb = project(b, camera)
            drawLine(
                color.copy(alpha = alpha),
                Offset(cx + na.x.toFloat() * unit, cy - na.y.toFloat() * unit),
                Offset(cx + nb.x.toFloat() * unit, cy - nb.y.toFloat() * unit),
                width,
            )
        }
    }
}

/** Короткий «хвост» орбиты позади спутника: градиент затухания от головы к хвосту. */
internal fun DrawScope.drawSatelliteTail(
    spec: SatelliteOrbitSpec,
    days: Double,
    earth: Vec3,
    camera: Camera,
    color: Color,
    lineOpacity: Float,
    alpha: Float,
    cx: Float,
    cy: Float,
    unit: Float,
) {
    val m0 = spec.phaseRad + 2.0 * PI * (days / spec.periodDays)
    val inc = spec.inclinationDeg * PI / 180.0
    val node = spec.nodeDeg * PI / 180.0
    val n = 12
    val span = 0.6
    val pts = (0..n).map { i ->
        val m = m0 - span * i / n
        val r = spec.radius * (1.0 - spec.eccentricity * cos(m))
        Vec3(earth.x + r * cos(m), earth.y + r * sin(m), earth.z + r * sin(inc) * sin(m + node))
    }
    val head = 0.6f * alpha * lineOpacity
    for (i in 0 until pts.size - 1) {
        val t = i.toFloat() / (pts.size - 1)
        val na = project(pts[i], camera)
        val nb = project(pts[i + 1], camera)
        drawLine(
            color.copy(alpha = head * (1f - 0.85f * t)),
            Offset(cx + na.x.toFloat() * unit, cy - na.y.toFloat() * unit),
            Offset(cx + nb.x.toFloat() * unit, cy - nb.y.toFloat() * unit),
            0.8.dp.toPx(),
        )
    }
}

/** Приглушение линий орбит при большом их числе, чтобы рой не сливался в слепящий клубок. */
internal fun autoOrbitDim(count: Int): Float {
    if (count <= ORBIT_DIM_START) return 1f
    return (1f / (1f + 0.02f * (count - ORBIT_DIM_START))).coerceAtLeast(0.25f)
}
