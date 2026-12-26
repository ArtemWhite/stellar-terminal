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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.adapters.driving.ui.theme.HudGlass
import com.artemwhite.client.adapters.driving.ui.theme.ModelMetal
import com.artemwhite.client.adapters.driving.ui.theme.ModelMetalEdge
import com.artemwhite.client.adapters.driving.ui.theme.ModelPanel
import com.artemwhite.client.adapters.driving.ui.theme.ModelPanelGrid
import com.artemwhite.client.core.domain.satellite3d.Face3
import com.artemwhite.client.core.domain.satellite3d.Module3
import com.artemwhite.client.core.domain.satellite3d.P3
import com.artemwhite.client.core.domain.satellite3d.SatelliteModel3
import com.artemwhite.client.core.domain.satellite3d.SurfaceKind
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

// --- Параметры турнтейбла-просмотрщика (все константы, не литералы в коде отрисовки) ---

private const val AUTO_ROT_SPEED = 0.30f   // рад/сек авто-вращения вокруг Y
private const val MIN_ZOOM = 0.5f          // множитель зума пользователя
private const val MAX_ZOOM = 5.0f
private const val FIT_FRACTION = 0.72      // доля радиуса холста, которую занимает модель
private const val PITCH_LIMIT = 1.35f      // ~77° — не даём перевернуть сцену через полюс
private const val INITIAL_PITCH = 0.38f
private const val HIT_RADIUS_PX = 26f      // радиус попадания по модулю (px)
private const val ZOOM_STEP = 0.02f
private const val ROTATE_STEP = 0.011f     // px перетаскивания → рад поворота

/**
 * Интерактивный просмотрщик процедурной 3D-модели объекта (§7): авто-вращение, painter's
 * algorithm по глубине, анимация панелей/антенн, свечение в цвет типа, выбор модуля кликом.
 * Чистая генерация модели — в `core/domain/satellite3d`; здесь только отрисовка и ввод.
 *
 * @param model       готовая модель (строится и кешируется вызывающим кодом по id объекта).
 * @param accentColor акцентный цвет типа (для свечения/контура/выбранного модуля).
 * @param fixedScale  фиксированный масштаб (рад холста на единицу модели) вместо авто-подгонки;
 *                    нужен, чтобы показать несколько моделей в одном масштабе (сравнение размеров).
 */
@Composable
fun SatelliteModelViewer(
    model: SatelliteModel3,
    accentColor: Color,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    autoRotate: Boolean = true,
    showLabel: Boolean = true,
    fixedScale: Double? = null,
) {
    val uiClock = remember { mutableFloatStateOf(0f) }
    val userYaw = remember { mutableFloatStateOf(0f) }
    val userPitch = remember { mutableFloatStateOf(INITIAL_PITCH) }
    val userZoom = remember { mutableFloatStateOf(1f) }
    val pan = remember { mutableStateOf(Offset.Zero) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var pendingTap by remember { mutableStateOf<Offset?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val baseZoom = remember(model, fixedScale) { fixedScale ?: (FIT_FRACTION / model.maxRadius) }

    // Таймер авто-вращения: тикает каждый кадр и перерисовывает Canvas.
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                uiClock.floatValue += ((now - last) / 1_000_000_000f)
                last = now
            }
        }
    }

    // Клик по модулю: считаем попадание против ТЕКУЩЕЙ камеры (вне фазы отрисовки).
    LaunchedEffect(pendingTap) {
        val tap = pendingTap ?: return@LaunchedEffect
        pendingTap = null
        val clock = uiClock.floatValue
        val yaw = if (autoRotate) (clock * AUTO_ROT_SPEED + userYaw.floatValue).toDouble() else userYaw.floatValue.toDouble()
        val zoom = baseZoom * userZoom.floatValue
        selectedKey = hitTest(
            model = model,
            tap = tap,
            size = Size(canvasSize.width.toFloat(), canvasSize.height.toFloat()),
            yaw = yaw,
            pitch = userPitch.floatValue.toDouble(),
            zoom = zoom,
            pan = pan.value,
            clock = clock,
        )
    }

    val selectedLabel = selectedKey?.let { k -> model.modules.firstOrNull { it.key == k }?.label }

    Box(modifier = modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(interactive) {
                    if (!interactive) return@pointerInput
                    val slopSq = viewConfiguration.touchSlop.toFloat().let { it * it }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var mode = 0 // 0 — не определено, 1 — поворот, 2 — сдвиг
                        var dragged = false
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
                                    dragged = true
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
                                if (!dragged) pendingTap = change.position
                                break
                            }
                        }
                    }
                },
        ) {
            val clock = uiClock.floatValue
            val yaw = if (autoRotate) (clock * AUTO_ROT_SPEED + userYaw.floatValue).toDouble() else userYaw.floatValue.toDouble()
            val pitch = userPitch.floatValue.toDouble()
            val zoom = baseZoom * userZoom.floatValue

            val unit = min(size.width, size.height) / 2f
            if (unit <= 0f) return@Canvas
            val center = Offset(size.width / 2f + pan.value.x, size.height / 2f + pan.value.y)

            // Мягкое свечение в цвет типа позади модели.
            drawCircle(accentColor.copy(alpha = 0.07f), radius = unit * 1.45f, center = center)
            drawCircle(accentColor.copy(alpha = 0.05f), radius = unit * 1.02f, center = center)

            val faces = projectModel(model, size, yaw, pitch, zoom, pan.value, clock).sortedBy { it.depth }
            val sel = selectedKey
            for (f in faces) {
                val selected = f.moduleKey == sel
                val fill = if (selected) accentColor.copy(alpha = 0.90f) else fillFor(f.kind, accentColor)
                val stroke = if (selected) accentColor else strokeFor(f.kind, accentColor)
                val path = Path().apply {
                    moveTo(f.points[0].x, f.points[0].y)
                    lineTo(f.points[1].x, f.points[1].y)
                    lineTo(f.points[2].x, f.points[2].y)
                    close()
                }
                drawPath(path, fill)
                drawPath(path, stroke, style = Stroke(width = 1f))
            }
        }

        if (showLabel) {
            ViewerTag(
                text = "ПРОЦЕДУРНАЯ МОДЕЛЬ",
                accent = accentColor,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            )
        }

        if (interactive) {
            HudButton(
                text = "СБРОС",
                onClick = {
                    userYaw.floatValue = 0f
                    userPitch.floatValue = INITIAL_PITCH
                    userZoom.floatValue = 1f
                    pan.value = Offset.Zero
                    selectedKey = null
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                accent = accentColor,
            )
        }

        if (selectedLabel != null) {
            ViewerTag(
                text = "МОДУЛЬ: ${selectedLabel.uppercase()}",
                accent = accentColor,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
            )
        }
    }
}

// --- Проекция модели (отрисовка, driving-адаптер) ---

/** Спроецированная грань: экранные точки, средняя глубина, тип и ключ модуля. */
private data class ProjFace(
    val points: List<Offset>,
    val depth: Float,
    val kind: SurfaceKind,
    val moduleKey: String,
)

/** Экранная точка с глубиной (z после поворота, до зума — для painter's algorithm). */
private data class ScreenPt(val point: Offset, val depth: Float)

/**
 * Турнтейбл-проекция всей модели: yaw вокруг Y, pitch вокруг X, ортографический зум.
 * Анимация модулей (панели — «слежение за Солнцем», антенны — покачивание) применяется
 * перед проекцией; модули поворачиваются вокруг собственного центроида.
 */
private fun projectModel(
    model: SatelliteModel3,
    size: Size,
    yaw: Double,
    pitch: Double,
    zoom: Double,
    pan: Offset,
    clock: Float,
): List<ProjFace> {
    val unit = min(size.width, size.height) / 2f
    if (unit <= 0f) return emptyList()
    val cx = size.width / 2f + pan.x
    val cy = size.height / 2f + pan.y
    val scale = unit * zoom
    val out = ArrayList<ProjFace>(model.modules.sumOf { it.faces.size })
    for (m in model.modules) {
        for (f in animateModule(m, clock)) {
            val pa = screen(f.a, yaw, pitch, scale, cx, cy)
            val pb = screen(f.b, yaw, pitch, scale, cx, cy)
            val pc = screen(f.c, yaw, pitch, scale, cx, cy)
            val depth = (pa.depth + pb.depth + pc.depth) / 3f
            out.add(ProjFace(listOf(pa.point, pb.point, pc.point), depth, f.kind, m.key))
        }
    }
    return out
}

private fun screen(p: P3, yaw: Double, pitch: Double, scale: Double, cx: Float, cy: Float): ScreenPt {
    val r = p.rotY(yaw).rotX(pitch)
    return ScreenPt(Offset((cx + r.x * scale).toFloat(), (cy - r.y * scale).toFloat()), r.z.toFloat())
}

/** Лёгкая анимация модуля: панели/радиаторы качаются вокруг Y (слежение), антенны/тарелки — вокруг Y (покачивание). */
private fun animateModule(m: Module3, clock: Float): List<Face3> {
    val pts = m.faces.flatMap { listOf(it.a, it.b, it.c) }
    if (pts.isEmpty()) return m.faces
    val c = P3(
        pts.sumOf { it.x } / pts.size,
        pts.sumOf { it.y } / pts.size,
        pts.sumOf { it.z } / pts.size,
    )
    val key = m.key.lowercase()
    val isPanel = key.contains("solar") || key.contains("radiator")
    val isAntenna = key.contains("dish") || key.contains("antenna") || key.contains("reflector") ||
        key.contains("horn") || key.contains("mast") || key.contains("arm") || key.contains("rod")
    val angle = when {
        isPanel -> sin(clock * 0.6) * 0.16
        isAntenna -> sin(clock * 0.9) * 0.11
        else -> 0.0
    }
    if (angle == 0.0) return m.faces
    return m.faces.map { f ->
        val t = { p: P3 -> c + (p - c).rotY(angle) }
        Face3(t(f.a), t(f.b), t(f.c), f.kind)
    }
}

/** Выбор модуля под тапом: ближайший центроид грани в радиусе, при равенстве — передний по глубине. */
private fun hitTest(
    model: SatelliteModel3,
    tap: Offset,
    size: Size,
    yaw: Double,
    pitch: Double,
    zoom: Double,
    pan: Offset,
    clock: Float,
): String? {
    var best: String? = null
    var bestDepth = Float.NEGATIVE_INFINITY
    for (f in projectModel(model, size, yaw, pitch, zoom, pan, clock)) {
        var sx = 0f
        var sy = 0f
        for (p in f.points) {
            sx += p.x
            sy += p.y
        }
        val cx = sx / f.points.size
        val cy = sy / f.points.size
        val dx = cx - tap.x
        val dy = cy - tap.y
        if (dx * dx + dy * dy <= HIT_RADIUS_PX * HIT_RADIUS_PX && f.depth > bestDepth) {
            best = f.moduleKey
            bestDepth = f.depth
        }
    }
    return best
}

// --- Цвета поверхностей ---

private fun fillFor(kind: SurfaceKind, accent: Color): Color = when (kind) {
    SurfaceKind.ACCENT -> accent.copy(alpha = 0.65f)
    SurfaceKind.PANEL -> ModelPanel
    SurfaceKind.BODY -> ModelMetal
}

private fun strokeFor(kind: SurfaceKind, accent: Color): Color = when (kind) {
    SurfaceKind.ACCENT -> accent
    SurfaceKind.PANEL -> lerp(ModelPanelGrid, accent, 0.30f)
    SurfaceKind.BODY -> lerp(ModelMetalEdge, accent, 0.30f)
}

/** Небольшой HUD-тег (метка модели / имя выбранного модуля). */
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
