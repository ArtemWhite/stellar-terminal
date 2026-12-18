package com.artemwhite.client.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.artemwhite.client.data.Camera
import com.artemwhite.client.data.MOON_RING
import com.artemwhite.client.data.Marker
import com.artemwhite.client.data.MarkerKind
import com.artemwhite.client.data.SATELLITE_RING
import com.artemwhite.client.data.SOLAR_BODIES
import com.artemwhite.client.data.Vec3
import com.artemwhite.client.data.buildMarkers
import com.artemwhite.client.data.deterministicUnitVector
import com.artemwhite.client.data.earthWorld
import com.artemwhite.client.data.layerAlpha
import com.artemwhite.client.data.levelForZoom
import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.ObjectStatus
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.data.objectWorldPosition
import com.artemwhite.client.data.orbitPathWorld3
import com.artemwhite.client.data.proceduralUniverseMarkers
import com.artemwhite.client.data.project
import com.artemwhite.client.data.rotate
import com.artemwhite.client.data.solarBodyFor
import com.artemwhite.client.data.toMath
import com.artemwhite.client.ui.common.color
import com.artemwhite.client.ui.theme.EvaBackground
import com.artemwhite.client.ui.theme.EvaBrown
import com.artemwhite.client.ui.theme.EvaCyan
import com.artemwhite.client.ui.theme.EvaDanger
import com.artemwhite.client.ui.theme.EvaSecondary
import com.artemwhite.client.ui.theme.EvaText
import com.artemwhite.client.ui.theme.EvaTextDim
import com.artemwhite.client.ui.theme.SentryGrid
import com.artemwhite.client.ui.theme.SentryOrbit
import com.artemwhite.client.ui.theme.SentrySunCore
import com.artemwhite.client.ui.theme.SentrySunHalo
import com.artemwhite.client.ui.theme.SentryTrajectory
import com.artemwhite.client.ui.theme.SentryVignette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Определяет, по какому объекту каталога пришёлся тап (ближайший видимый маркер). */
internal fun hitObjectId(
    offset: Offset,
    width: Float,
    height: Float,
    objects: List<SpaceObject>,
    days: Double,
    camera: Camera,
    objectFractions: Map<MarkerKind, Double> = emptyMap(),
): String? {
    val cx = width / 2f
    val cy = height / 2f
    val unit = min(width, height) / 2f
    if (unit <= 0f) return null
    val nx = (offset.x - cx) / unit
    val ny = (cy - offset.y) / unit

    var bestId: String? = null
    var bestDist = Double.MAX_VALUE
    for (m in buildMarkers(objects, days, camera, objectFractions = objectFractions)) {
        if (m.objectId == null || m.alpha < 0.3) continue
        val dx = m.x - nx
        val dy = m.y - ny
        val d = sqrt(dx * dx + dy * dy)
        val hit = max(m.radius * 1.5, 0.04)
        if (d < hit && d < bestDist) {
            bestId = m.objectId
            bestDist = d
        }
    }
    return bestId
}

/** Рисует карту: фон-звёзды с параллаксом, виньетку, траектории, маркеры и подписи. */
internal fun DrawScope.drawSpaceMap(
    objects: List<SpaceObject>,
    days: Double,
    camera: Camera,
    focusObjectId: String?,
    selectedId: String?,
    pulse: Float,
    trajectoryTypes: Set<MarkerKind>,
    trajectoryCount: Int,
    filterCategories: Set<ObjectCategory>,
    filterStatus: ObjectStatus?,
    objectFractions: Map<MarkerKind, Double> = emptyMap(),
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val unit = min(size.width, size.height) / 2f

    // 1) Фон.
    drawRect(EvaBackground)

    // 2) Звёздная пыль с параллаксом (вращается вместе с камерой).
    for (i in 0 until 120) {
        val (ux, uy, uz) = deterministicUnitVector("bg$i")
        val r = Vec3(ux, uy, uz).rotate(camera.yaw, camera.pitch)
        val px = cx + r.x.toFloat() * size.width * 0.55f
        val py = cy - r.y.toFloat() * size.height * 0.55f
        val depth = ((r.z + 1.0) / 2.0).toFloat()
        val alpha = 0.10f + 0.45f * depth
        val color = when (i % 3) {
            0 -> EvaText
            1 -> EvaCyan
            else -> EvaSecondary
        }.copy(alpha = alpha)
        drawCircle(color = color, radius = (0.6f + 1.3f * depth), center = Offset(px, py))
    }

    // 3) Едва заметная сетка.
    val gridStep = 44.dp.toPx()
    val gridColor = SentryGrid.copy(alpha = 0.05f)
    var gx = 0f
    while (gx < size.width) {
        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), 1.dp.toPx())
        gx += gridStep
    }
    var gy = 0f
    while (gy < size.height) {
        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx())
        gy += gridStep
    }

    // 4) Виньетка (затемнение краёв).
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, SentryVignette.copy(alpha = 0.75f)),
            center = Offset(cx, cy),
            radius = max(size.width, size.height) * 0.75f,
        ),
    )

    val level = levelForZoom(camera.zoom)
    val solarAlpha = layerAlpha(MarkerKind.PLANET, level.toFloat()).toFloat()

    // 5) Траектории выбранных типов тел (число ограничено траекторией пользователя).
    if (solarAlpha > 0.02f && trajectoryTypes.isNotEmpty() && trajectoryCount > 0) {
        val earthPos = earthWorld(objects, days)
        var drawn = 0

        if (MarkerKind.PLANET in trajectoryTypes) {
            for (body in SOLAR_BODIES) {
                val orbit = body.orbit ?: continue
                if (drawn >= trajectoryCount) break
                drawRing(orbitPathWorld3(orbit), camera, SentryOrbit, 0.10f * solarAlpha, 3.dp.toPx(), cx, cy, unit)
                drawRing(orbitPathWorld3(orbit), camera, SentryOrbit, 0.55f * solarAlpha, 1.dp.toPx(), cx, cy, unit)
                drawn++
            }
        }
        val astEnabled = MarkerKind.ASTEROID in trajectoryTypes
        val cometEnabled = MarkerKind.COMET in trajectoryTypes
        if (astEnabled || cometEnabled) {
            for (obj in objects) {
                if (drawn >= trajectoryCount) break
                val ok = (obj.category == ObjectCategory.ASTEROID && astEnabled) ||
                    (obj.category == ObjectCategory.COMET && cometEnabled)
                if (!ok) continue
                val orbit = obj.orbitalElements?.toMath() ?: continue
                val color = if (obj.category == ObjectCategory.ASTEROID) EvaBrown else SentryTrajectory
                drawRing(orbitPathWorld3(orbit), camera, color, 0.16f * solarAlpha, 1.dp.toPx(), cx, cy, unit)
                drawn++
            }
        }
        if (MarkerKind.SATELLITE in trajectoryTypes) {
            for (obj in objects) {
                if (drawn >= trajectoryCount) break
                if (obj.category != ObjectCategory.SATELLITE) continue
                drawRing3(earthPos, SATELLITE_RING, camera, EvaCyan, 0.4f * solarAlpha, cx, cy, unit)
                drawn++
            }
        }
        if (MarkerKind.MOON in trajectoryTypes) {
            for (obj in objects) {
                if (drawn >= trajectoryCount) break
                if (obj.category != ObjectCategory.MOON) continue
                val parent = obj.parentObjectId?.let { pid -> objects.firstOrNull { it.id == pid } }
                val parentPos = parent?.let { objectWorldPosition(it, objects, days) } ?: earthPos
                drawRing3(parentPos, MOON_RING, camera, EvaCyan, 0.4f * solarAlpha, cx, cy, unit)
                drawn++
            }
        }
    }

    // 5.1) Траектория выделенного объекта — яркая подсветка.
    if (selectedId != null) {
        val sel = objects.firstOrNull { it.id == selectedId }
        val orbit = sel?.orbitalElements?.toMath() ?: sel?.let { solarBodyFor(it)?.orbit }
        when (sel?.category) {
            ObjectCategory.PLANET, ObjectCategory.ASTEROID, ObjectCategory.COMET ->
                orbit?.let { drawRing(orbitPathWorld3(it), camera, EvaDanger, 0.95f, 2.5.dp.toPx(), cx, cy, unit) }
            ObjectCategory.SATELLITE ->
                drawRing3(earthWorld(objects, days), SATELLITE_RING, camera, EvaDanger, 0.95f, cx, cy, unit)
            ObjectCategory.MOON -> {
                val parent = sel.parentObjectId?.let { pid -> objects.firstOrNull { it.id == pid } }
                val parentPos = parent?.let { objectWorldPosition(it, objects, days) } ?: earthWorld(objects, days)
                drawRing3(parentPos, MOON_RING, camera, EvaDanger, 0.95f, cx, cy, unit)
            }
            else -> {}
        }
    }

    // 5.5) Процедурные тела дальнего космоса (без названий) — наполняют вселенную при отдалении.
    for (m in proceduralUniverseMarkers(camera).sortedBy { it.depth }) {
        if (m.alpha <= 0.03) continue
        val a = m.alpha.toFloat()
        val px = cx + m.x.toFloat() * unit
        val py = cy - m.y.toFloat() * unit
        val baseR = (m.radius.toFloat() * unit).coerceAtLeast(1.5f)
        val color = m.category.color()
        if (m.kind == MarkerKind.NEBULA || m.kind == MarkerKind.GALAXY) {
            // Туманности/галактики — мягкие размытые пятна.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.35f * a), color.copy(alpha = 0f)),
                    center = Offset(px, py),
                    radius = baseR * 6f,
                ),
                radius = baseR * 6f,
                center = Offset(px, py),
            )
        } else {
            drawCircle(color.copy(alpha = a), radius = baseR, center = Offset(px, py))
        }
    }

    // 6) Маркеры (от дальних к ближним), с фильтром отображения.
    for (m in buildMarkers(objects, days, camera, focusObjectId, objectFractions).sortedBy { it.depth }) {
        if (m.alpha <= 0.02) continue
        if (filterStatus != null) {
            val st = m.objectId?.let { id -> objects.firstOrNull { it.id == id }?.status }
            if (st != null && st != filterStatus) continue
        }
        val isBig = m.kind == MarkerKind.SUN || m.kind == MarkerKind.PLANET
        val isFiltered = filterCategories.isNotEmpty() && m.category !in filterCategories
        if (isFiltered && !isBig) continue // маленькие тела не из выбранных категорий — скрыть
        val gray = isFiltered && isBig
        val color = if (gray) EvaTextDim else m.category.color()
        val a = m.alpha.toFloat()
        val px = cx + m.x.toFloat() * unit
        val py = cy - m.y.toFloat() * unit
        val baseR = (m.radius.toFloat() * unit).coerceAtLeast(2f)

        if (gray) {
            drawCircle(color.copy(alpha = 0.4f * a), radius = baseR, center = Offset(px, py))
        } else if (m.kind == MarkerKind.SUN) {
            // Солнце — радиальное свечение.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SentrySunCore.copy(alpha = 0.9f * a), SentrySunHalo.copy(alpha = 0.28f * a), Color.Transparent),
                    center = Offset(px, py),
                    radius = baseR * 7f,
                ),
                radius = baseR * 7f,
                center = Offset(px, py),
            )
            drawCircle(SentrySunCore.copy(alpha = a), radius = baseR, center = Offset(px, py))
        } else {
            drawCircle(color.copy(alpha = 0.12f * a), radius = baseR * 3f, center = Offset(px, py))
            drawCircle(color.copy(alpha = a), radius = baseR, center = Offset(px, py))
            if (m.kind == MarkerKind.PLANET || m.kind == MarkerKind.MOON || m.kind == MarkerKind.SATELLITE) {
                drawCircle(color.copy(alpha = 0.7f * a), radius = baseR * 1.7f, center = Offset(px, py), style = Stroke(1.dp.toPx()))
            }
        }

        // Ретикул выделения: красное кольцо + риски + пульс.
        if (m.objectId == selectedId || m.objectId == focusObjectId) {
            drawReticle(px, py, baseR, pulse)
        }

        // Подписи — только у значимых тел и выбранного (антиперекрытие).
        if (m.label.isNotBlank() && m.alpha >= 0.4 && shouldLabel(m, selectedId, focusObjectId)) {
            val labelColor = if (m.objectId == selectedId || m.objectId == focusObjectId) EvaDanger else color.copy(alpha = a)
            val labelX = px + baseR + 4f
            val labelY = py - labelStyle.fontSize.value / 2f
            // drawText падает с «maxWidth must be >= minWidth», если подпись уходит за
            // правый/нижний край холста: textLayoutConstraints вычитает topLeft из размера
            // холста и получает отрицательную max-ширину/высоту. Такие подписи всё равно
            // не видны — пропускаем их.
            if (labelX < size.width && labelY < size.height) {
                drawText(
                    textMeasurer = textMeasurer,
                    text = m.label,
                    topLeft = Offset(labelX, labelY),
                    style = labelStyle.copy(color = labelColor),
                )
            }
        }
    }
}

internal fun DrawScope.drawRing(
    pts: List<Vec3>,
    camera: Camera,
    color: Color,
    alpha: Float,
    strokeWidth: Float,
    cx: Float,
    cy: Float,
    unit: Float,
) {
    if (pts.size < 2) return
    for (i in pts.indices) {
        val a = pts[i]
        val b = pts[(i + 1) % pts.size]
        val na = project(a, camera)
        val nb = project(b, camera)
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(cx + na.x.toFloat() * unit, cy - na.y.toFloat() * unit),
            end = Offset(cx + nb.x.toFloat() * unit, cy - nb.y.toFloat() * unit),
            strokeWidth = strokeWidth,
        )
    }
}

internal fun DrawScope.drawRing3(
    centerWorld: Vec3,
    radius: Double,
    camera: Camera,
    color: Color,
    alpha: Float,
    cx: Float,
    cy: Float,
    unit: Float,
) {
    val segments = 48
    var prev: Offset? = null
    for (i in 0..segments) {
        val t = 2.0 * PI * i / segments
        val p = Vec3(centerWorld.x + radius * cos(t), centerWorld.y + radius * sin(t), centerWorld.z)
        val np = project(p, camera)
        val cur = Offset(cx + np.x.toFloat() * unit, cy - np.y.toFloat() * unit)
        if (prev != null) drawLine(color.copy(alpha = alpha), prev, cur, 1.dp.toPx())
        prev = cur
    }
}

internal fun shouldLabel(m: Marker, selectedId: String?, focusId: String?): Boolean =
    m.objectId == selectedId || m.objectId == focusId ||
        m.kind == MarkerKind.SUN || m.kind == MarkerKind.PLANET ||
        m.kind == MarkerKind.MOON || m.kind == MarkerKind.SATELLITE ||
        m.kind == MarkerKind.NEBULA || m.kind == MarkerKind.GALAXY

internal fun DrawScope.drawReticle(px: Float, py: Float, baseR: Float, pulse: Float) {
    val ring = baseR * (2.4f + 0.4f * pulse)
    drawCircle(EvaDanger, radius = ring, center = Offset(px, py), style = Stroke(1.5.dp.toPx()))
    val tick = baseR * 3.4f
    val inner = baseR * 2.0f
    val w = 1.5.dp.toPx()
    drawLine(EvaDanger, Offset(px - tick, py), Offset(px - inner, py), w)
    drawLine(EvaDanger, Offset(px + tick, py), Offset(px + inner, py), w)
    drawLine(EvaDanger, Offset(px, py - tick), Offset(px, py - inner), w)
    drawLine(EvaDanger, Offset(px, py + tick), Offset(px, py + inner), w)
}
