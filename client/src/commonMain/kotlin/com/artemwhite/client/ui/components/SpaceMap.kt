package com.artemwhite.client.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.artemwhite.client.data.Camera
import com.artemwhite.client.data.MarkerKind
import com.artemwhite.client.data.Vec3
import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.ObjectStatus
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.data.focusZoomFor
import com.artemwhite.client.data.objectWorldPosition
import com.artemwhite.client.data.unrotate
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Скорость течения времени по умолчанию (дней за секунду реального времени). */
private const val DEFAULT_DAYS_PER_SECOND = 1.0f

/** Максимальный наклон камеры: почти полный оборот, чтобы смотреть и «ниже» эклиптики. */
private val PITCH_LIMIT = (PI - 0.02).toFloat()

/** Диапазон зума камеры. */
private const val MIN_ZOOM = 0.2f
private const val MAX_ZOOM = 8f

/** Число траекторий по умолчанию (совпадает с чипом «60», чтобы тот был выделен). */
private const val DEFAULT_TRAJECTORY_COUNT = 60

/**
 * Интерактивная карта космоса «SENTRY»: 3D-камера + HUD-панели.
 *
 * - Перетаскивание — свободное перемещение по вселенной (сдвиг центра камеры).
 * - Shift+перетаскивание или правый клик — вращение камеры (yaw 360°, pitch через «горизонт»).
 * - Колесо мыши / щипок — экспоненциальный зум; кнопки «+»/«−» в легенде — точный шаг.
 * - Тап по объекту — выделение и плавающая карточка с орбитальными данными.
 * - Панель TRAJECTORY — число траекторий, выбор типов тел, фильтр отображения.
 * - Солнечная система скрыта на галактическом масштабе; луны проявляются при приближении.
 *
 * HUD-компоненты вынесены в SpaceMapHud.kt, отрисовка — в SpaceMapDraw.kt, чтобы
 * не раздувать этот файл (строгая ООП-декомпозиция).
 */
@Composable
fun SpaceMap(
    objects: List<SpaceObject>,
    modifier: Modifier = Modifier,
    focusObjectId: String? = null,
    interactive: Boolean = true,
    onOpenDetail: (String) -> Unit = {},
) {
    val daysState = remember { mutableFloatStateOf(0f) }
    val uiClock = remember { mutableFloatStateOf(0f) }
    var timeScale by remember { mutableFloatStateOf(DEFAULT_DAYS_PER_SECOND) }
    var paused by remember { mutableStateOf(false) }
    var yaw by remember { mutableFloatStateOf(0f) }
    var pitch by remember { mutableFloatStateOf(0.5f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var center by remember { mutableStateOf(Vec3(0.0, 0.0, 0.0)) }
    var selected by remember { mutableStateOf<SpaceObject?>(null) }

    var trajectoryTypes by remember { mutableStateOf(setOf(MarkerKind.PLANET, MarkerKind.ASTEROID, MarkerKind.COMET)) }
    var trajectoryCount by remember { mutableIntStateOf(DEFAULT_TRAJECTORY_COUNT) }
    var filterCategories by remember { mutableStateOf<Set<ObjectCategory>>(emptySet()) }
    var filterStatus by remember { mutableStateOf<ObjectStatus?>(null) }
    // Плотность отображения «многочисленных» тел — свой ползунок на каждый тип (в TRAJECTORY).
    var objectPercents by remember {
        mutableStateOf(
            mapOf(
                MarkerKind.ASTEROID to 100,
                MarkerKind.COMET to 100,
                MarkerKind.MOON to 100,
                MarkerKind.SATELLITE to 100,
            ),
        )
    }

    // read через .value внутри долгоживущих лямбд (pointerInput / LaunchedEffect),
    // чтобы не захватывать устаревшие значения.
    val objectsState = rememberUpdatedState(objects)
    val focusState = rememberUpdatedState(focusObjectId)
    val onOpenState = rememberUpdatedState(onOpenDetail)
    val pausedState = rememberUpdatedState(paused)
    val timeScaleState = rememberUpdatedState(timeScale)
    val objectFractionsState = rememberUpdatedState(objectPercents.mapValues { (_, pct) -> pct / 100.0 })

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall

    // Автофокус: при открытии карты по конкретному объекту наводим камеру на его систему.
    // Ключ — сам объект (а не список целиком), чтобы прогрессивная подгрузка порций
    // не перезапускала наведение камеры на каждой новой странице.
    val focusTarget = focusObjectId?.let { fid -> objects.firstOrNull { it.id == fid } }
    LaunchedEffect(focusTarget) {
        val obj = focusTarget ?: return@LaunchedEffect
        center = objectWorldPosition(obj, objectsState.value, daysState.floatValue.toDouble())
        yaw = 0f
        pitch = 0.4f
        zoom = focusZoomFor(obj).toFloat()
    }

    // Единый цикл анимации: uiClock тикает всегда (для пульса выделения),
    // модельное время — только когда не пауза.
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1_000_000_000.0
                    uiClock.floatValue = (uiClock.floatValue + dt).toFloat()
                    if (!pausedState.value) {
                        daysState.floatValue = (daysState.floatValue + dt * timeScaleState.value).toFloat()
                    }
                }
                last = now
            }
        }
    }

    Box(modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (interactive) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Scroll) {
                                        val ch = event.changes.firstOrNull()
                                        if (ch != null && ch.scrollDelta.y != 0f) {
                                            zoom = (zoom * exp(-ch.scrollDelta.y * 0.02f)).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                            ch.consume()
                                        }
                                    }
                                }
                            }
                        }
                    } else Modifier,
                )
                .then(
                    if (interactive) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var mode = 0 // 0 — не решено, 1 — перемещение, 2 — вращение
                                var consumed = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Scroll) continue
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.pressed) {
                                        val dragDelta = change.position - down.position
                                        val moved = dragDelta.x * dragDelta.x + dragDelta.y * dragDelta.y >
                                            viewConfiguration.touchSlop * viewConfiguration.touchSlop
                                        if (mode != 0 || moved) {
                                            if (mode == 0) mode = if (event.buttons.isSecondaryPressed || event.keyboardModifiers.isShiftPressed) 2 else 1
                                            val d = change.position - change.previousPosition
                                            if (mode == 1) {
                                                // Перемещение по вселенной: сдвигаем центр камеры в плоскости экрана.
                                                val unit = min(size.width, size.height) / 2f
                                                val s = 1.0 / (unit * zoom).toDouble()
                                                val viewDelta = Vec3(d.x.toDouble() * s, -d.y.toDouble() * s, 0.0)
                                                    .unrotate(yaw.toDouble(), pitch.toDouble())
                                                center = center - viewDelta
                                            } else {
                                                yaw += d.x * 0.01f
                                                pitch = (pitch + d.y * 0.01f).coerceIn(-PITCH_LIMIT, PITCH_LIMIT)
                                            }
                                            change.consume()
                                            consumed = true
                                        }
                                    } else {
                                        if (mode == 0 && !consumed) {
                                            val id = hitObjectId(
                                                offset = change.position,
                                                width = size.width.toFloat(),
                                                height = size.height.toFloat(),
                                                objects = objectsState.value,
                                                days = daysState.floatValue.toDouble(),
                                                camera = Camera(yaw.toDouble(), pitch.toDouble(), zoom.toDouble(), center),
                                                objectFractions = objectFractionsState.value,
                                            )
                                            selected = if (id != null) objectsState.value.firstOrNull { it.id == id } else null
                                        }
                                        break
                                    }
                                }
                            }
                        }
                    } else Modifier,
                ),
        ) {
            drawSpaceMap(
                objects = objectsState.value,
                days = daysState.floatValue.toDouble(),
                camera = Camera(yaw.toDouble(), pitch.toDouble(), zoom.toDouble(), center),
                focusObjectId = focusState.value,
                selectedId = selected?.id,
                pulse = sin(uiClock.floatValue * 3f),
                trajectoryTypes = trajectoryTypes,
                trajectoryCount = trajectoryCount,
                filterCategories = filterCategories,
                filterStatus = filterStatus,
                objectFractions = objectFractionsState.value,
                textMeasurer = textMeasurer,
                labelStyle = labelStyle,
            )
        }

        if (interactive) {
            Legend(
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                onZoomIn = { zoom = (zoom * 1.4f).coerceIn(MIN_ZOOM, MAX_ZOOM) },
                onZoomOut = { zoom = (zoom / 1.4f).coerceIn(MIN_ZOOM, MAX_ZOOM) },
            )
            TrajectoryPanel(
                types = trajectoryTypes,
                count = trajectoryCount,
                categories = filterCategories,
                status = filterStatus,
                objectPercents = objectPercents,
                onToggleType = { k -> trajectoryTypes = if (k in trajectoryTypes) trajectoryTypes - k else trajectoryTypes + k },
                onCount = { trajectoryCount = it },
                onToggleCategory = { c -> filterCategories = if (c in filterCategories) filterCategories - c else filterCategories + c },
                onClearCategories = { filterCategories = emptySet() },
                onStatus = { filterStatus = it },
                onObjectPercent = { k, pct -> objectPercents = objectPercents + (k to pct) },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            )
            val sel = selected
            if (sel != null) {
                InfoCard(
                    obj = sel,
                    objects = objectsState.value,
                    onOpenDetail = { onOpenState.value(sel.id) },
                    onOpenSystem = {
                        center = objectWorldPosition(sel, objectsState.value, daysState.floatValue.toDouble())
                        zoom = 1.0f
                        pitch = 0.35f
                        yaw = 0f
                    },
                    onClose = { selected = null },
                    modifier = Modifier.align(Alignment.CenterStart).padding(12.dp).widthIn(max = 340.dp),
                )
            }
            MissionTime(
                days = daysState.floatValue,
                timeScale = timeScale,
                paused = paused,
                onTogglePause = { paused = !paused },
                onTimeScaleChange = { timeScale = it },
                onNow = { daysState.floatValue = 0f },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            )
        }
    }
}
