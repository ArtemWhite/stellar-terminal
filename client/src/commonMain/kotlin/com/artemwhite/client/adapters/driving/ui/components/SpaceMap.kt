package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.artemwhite.client.core.domain.spacemap.Camera
import com.artemwhite.client.core.domain.settings.BackgroundEffects
import com.artemwhite.client.core.domain.settings.MapSettings
import com.artemwhite.client.core.domain.spacemap.EARTH_RADIUS
import com.artemwhite.client.core.domain.spacemap.SpaceObjectIndex
import com.artemwhite.client.core.domain.spacemap.Vec3
import com.artemwhite.client.core.domain.spacemap.earthWorld
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.spacemap.focusZoomFor
import com.artemwhite.client.core.domain.spacemap.objectWorldPosition
import com.artemwhite.client.core.domain.spacemap.project
import com.artemwhite.client.core.domain.spacemap.unrotate
import com.artemwhite.client.core.domain.satellite.visibleSatelliteIds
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
private const val MAX_ZOOM = 40f

/** Зум локальной карты Земли: достаточно близко, чтобы семья спутников (LEO..GEO)
 *  разошлась вокруг Земли, но GEO-кольцо (~0.163) ещё помещалось в обзор. */
private const val EARTH_LOCAL_ZOOM = 4f

/** Порог зума, при котором на глобальной карте появляется приглашение на локальную карту. */
private const val LOCAL_EARTH_ZOOM_THRESHOLD = 4f

/** Порог близости центра камеры к Земле (норм. единицы) для того же приглашения. */
private const val LOCAL_EARTH_DISTANCE_THRESHOLD = 0.2

/** Дистанция камеры до Земли, на которой станции проявляются на глобальной карте. */
private const val STATION_VISIBLE_DISTANCE = 0.35

/** Длительность фейд-ина станций на глобальной карте (секунд). */
private const val STATION_FADE_SECONDS = 0.35f

/** Длительность волны проявления спутников на локальной карте (секунд). */
private const val SATELLITE_WAVE_SECONDS = 0.75f

/** Длительность анимации погружения в локальную карту Земли (мс). */
private const val ENTRY_DIVE_MILLIS = 850

/** Длительность зеркальной анимации выхода из локальной карты Земли (мс). */
private const val EXIT_DIVE_MILLIS = 550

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

/** Линейно подводит [cur] к [target] не быстрее, чем на [maxDelta] за шаг. */
private fun approach(cur: Float, target: Float, maxDelta: Float): Float {
    val d = target - cur
    return cur + d.coerceIn(-maxDelta, maxDelta)
}

/** Попадает ли экранная точка [pos] в диск Земли (для тапа/ховера на глобальной карте).
 *  Диск — это спроецированный центр Земли с радиусом [earthTapRadiusPx]; тот же расчёт,
 *  что рисует прицел в [drawSpaceMap], чтобы зона наведения совпадала с видимым кольцом. */
private fun isOverEarthDisc(
    pos: Offset,
    width: Int,
    height: Int,
    yaw: Float,
    pitch: Float,
    zoom: Float,
    center: Vec3,
    objects: List<SpaceObject>,
    days: Double,
    index: SpaceObjectIndex,
): Boolean {
    val cx = width / 2f
    val cy = height / 2f
    val unit = min(width, height) / 2f
    if (unit <= 0f) return false
    val ep = project(
        earthWorld(objects, days, index),
        Camera(yaw.toDouble(), pitch.toDouble(), zoom.toDouble(), center),
    )
    val ex = cx + ep.x.toFloat() * unit
    val ey = cy - ep.y.toFloat() * unit
    val r = earthTapRadiusPx(zoom.toDouble(), unit)
    val dx = pos.x - ex
    val dy = pos.y - ey
    return dx * dx + dy * dy <= r * r
}

@Composable
fun SpaceMap(
    objects: List<SpaceObject>,
    modifier: Modifier = Modifier,
    focusObjectId: String? = null,
    interactive: Boolean = true,
    onOpenDetail: (String) -> Unit = {},
    showAllSatellites: Boolean = false,
    focusEarth: Boolean = false,
    onOpenLocalEarth: (() -> Unit)? = null,
    settings: MapSettings = MapSettings(),
    onSettingsChange: (MapSettings) -> Unit = {},
    exitTrigger: Int = 0,
    onExitComplete: () -> Unit = {},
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
    // Непрерывное отслеживание фокусного объекта: true — камера следует за объектом по
    // орбите, false — ручное перемещение сняло отслеживание (до смены фокуса).
    var trackingFocus by remember { mutableStateOf(false) }

    // Настройки отображения вынесены наружу (persist между экранами) — здесь только читаем.
    val trajectoryTypes = settings.trajectoryTypes
    val trajectoryCount = settings.trajectoryCount
    val filterCategories = settings.filterCategories
    val filterStatus = settings.filterStatus
    val objectPercents = settings.objectPercents

    // read через .value внутри долгоживущих лямбд (pointerInput / LaunchedEffect),
    // чтобы не захватывать устаревшие значения.
    val objectsState = rememberUpdatedState(objects)
    val focusState = rememberUpdatedState(focusObjectId)
    val onOpenState = rememberUpdatedState(onOpenDetail)
    val pausedState = rememberUpdatedState(paused)
    val timeScaleState = rememberUpdatedState(timeScale)
    val objectFractionsState = rememberUpdatedState(objectPercents.mapValues { (_, pct) -> pct / 100.0 })
    val trackingFocusState = rememberUpdatedState(trackingFocus)
    val focusEarthState = rememberUpdatedState(focusEarth)
    val onOpenLocalState = rememberUpdatedState(onOpenLocalEarth)
    // Индекс каталога — один на список объектов (пересобирается только при подгрузке),
    // чтобы отслеживание фокуса не строило его заново на каждом кадре.
    val objectIndex = remember(objects) { SpaceObjectIndex.of(objects) }
    val objectIndexState = rememberUpdatedState(objectIndex)

    // Видимые спутники по независимым настройкам типов (детерминированный отбор, стабильный
    // между кадрами). Пересчитывается при смене объектов, настроек типов или фокуса.
    val showAllSatellitesState = rememberUpdatedState(showAllSatellites)
    val orbitShellBaseState = rememberUpdatedState(settings.orbitShellBase)
    val backgroundEffectsState = rememberUpdatedState(settings.backgroundEffects)
    val visibleSatIds = remember(objects, settings.satelliteTypes, focusObjectId) {
        visibleSatelliteIds(objects, settings.satelliteTypes, focusObjectId)
    }
    // Прогресс проявления станций (глобальная карта) и волны спутников (локальная карта).
    var stationReveal by remember { mutableFloatStateOf(0f) }
    var satelliteRevealT by remember { mutableFloatStateOf(0f) }
    // Прогресс погружения в локальную карту Земли: 0 → 1 на входе, 1 → 0 на выходе.
    // Драйвит ревил каркаса Земли и оболочки (см. drawSpaceMap reveal).
    val entryProgress = remember { Animatable(0f) }
    // Наведён ли курсор на диск Земли (глобальная карта): показывает прицел «ENTER EARTH LOCAL MAP».
    var earthHover by remember { mutableStateOf(false) }

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall

    // Фон «Матрица» локальной карты: состояние дождя + однократно собранный атлас глифов.
    val matrixRain = remember { MatrixRain(MATRIX_COLUMNS_TARGET) }
    val glyphAtlas = remember { buildGlyphAtlas(textMeasurer, labelStyle) }
    // Скользящее среднее кадра (с) — сигнал автоснижения числа столбцов дождя при перегрузке.
    var emaDt by remember { mutableFloatStateOf(0.033f) }

    // Автофокус: при открытии карты по конкретному объекту наводим камеру на его систему.
    // Ключ — сам объект (а не список целиком), чтобы прогрессивная подгрузка порций
    // не перезапускала наведение камеры на каждой новой странице.
    val focusTarget = focusObjectId?.let { fid -> objects.firstOrNull { it.id == fid } }
    val focusTargetState = rememberUpdatedState(focusTarget)
    LaunchedEffect(focusTarget) {
        val obj = focusTarget ?: return@LaunchedEffect
        center = objectWorldPosition(obj, objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value, orbitShellBaseState.value)
        yaw = 0f
        pitch = 0.4f
        zoom = focusZoomFor(obj).toFloat()
        // Включаем отслеживание: объект движется по орбите, камера следует за ним.
        trackingFocus = true
    }

    // Локальная карта Земли: наводим камеру на Землю и плавно погружаемся (зум 1.0 → 4.0),
    // отслеживая Землю по орбите. Ревил каркаса/оболочки едет от entryProgress.
    LaunchedEffect(focusEarth) {
        if (!focusEarth) return@LaunchedEffect
        center = earthWorld(objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value)
        yaw = 0f
        pitch = 0.4f
        trackingFocus = true
        val startZoom = zoom
        if (settings.backgroundEffects == BackgroundEffects.OFF) {
            // Без эффектов — мгновенный переход без ныряния.
            zoom = EARTH_LOCAL_ZOOM
            entryProgress.snapTo(1f)
        } else {
            entryProgress.animateTo(1f, tween(ENTRY_DIVE_MILLIS, easing = FastOutSlowInEasing)) {
                zoom = startZoom + (EARTH_LOCAL_ZOOM - startZoom) * value
            }
        }
    }

    // Выход из локальной карты: зеркальное погружение (зум 4.0 → 1.0, ревил 1 → 0),
    // затем завершающий колбэк (навигация назад).
    LaunchedEffect(exitTrigger) {
        if (exitTrigger == 0) return@LaunchedEffect
        if (settings.backgroundEffects == BackgroundEffects.OFF) {
            entryProgress.snapTo(0f)
        } else {
            entryProgress.animateTo(0f, tween(EXIT_DIVE_MILLIS, easing = FastOutSlowInEasing)) {
                zoom = 1f + (EARTH_LOCAL_ZOOM - 1f) * value
            }
        }
        onExitComplete()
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
                    // Станции на глобальной карте — фейд-ин при приближении к Земле.
                    val earthPos = earthWorld(objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value)
                    val distToEarth = (center - earthPos).length()
                    val stationTarget = if (!showAllSatellitesState.value && distToEarth < STATION_VISIBLE_DISTANCE) 1f else 0f
                    stationReveal = approach(stationReveal, stationTarget, (dt / STATION_FADE_SECONDS).toFloat())
                    // Волна проявления спутников на локальной карте — нарастает при входе,
                    // сбрасывается при выходе (настройки сохраняются, волна проигрывается заново).
                    val waveTarget = if (showAllSatellitesState.value) 1f else 0f
                    satelliteRevealT = approach(satelliteRevealT, waveTarget, (dt / SATELLITE_WAVE_SECONDS).toFloat())
                    // Фон «Матрица»: скользящее среднее кадра + продвижение дождя; при перегрузке
                    // режем сначала столбцы дождя (не спутники), при запасе — наращиваем до цели.
                    emaDt = emaDt * 0.9f + dt.toFloat() * 0.1f
                    if (showAllSatellitesState.value && backgroundEffectsState.value != BackgroundEffects.OFF) {
                        val boost = if (entryProgress.isRunning) 2.2f else 1f
                        matrixRain.advance(dt.toFloat(), boost)
                        matrixRain.setActiveColumns(
                            if (emaDt > MATRIX_FRAME_BUDGET_OVER) MATRIX_COLUMNS_MIN
                            else if (emaDt < MATRIX_FRAME_BUDGET_UNDER) MATRIX_COLUMNS_TARGET
                            else matrixRain.activeColumns,
                        )
                    }
                }
                // Непрерывное отслеживание фокусного объекта: держим центр камеры на нём,
                // пока объект движется по орбите (снимается ручным перемещением карты).
                if (trackingFocusState.value) {
                    val obj = focusTargetState.value
                    when {
                        focusEarthState.value ->
                            center = earthWorld(objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value)
                        obj != null ->
                            center = objectWorldPosition(obj, objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value, orbitShellBaseState.value)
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
                                                trackingFocus = false // ручное перемещение снимает отслеживание
                                            } else {
                                                yaw += d.x * 0.01f
                                                pitch = (pitch + d.y * 0.01f).coerceIn(-PITCH_LIMIT, PITCH_LIMIT)
                                            }
                                            change.consume()
                                            consumed = true
                                        }
                                    } else {
                                        if (mode == 0 && !consumed) {
                                            // Тап по диску Земли на глобальной карте — вход на локальную карту.
                                            val openLocal = onOpenLocalState.value
                                            val onEarth = openLocal != null && !showAllSatellites &&
                                                isOverEarthDisc(change.position, size.width, size.height, yaw, pitch, zoom, center, objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value)
                                            if (onEarth) {
                                                openLocal()
                                            } else {
                                                val id = hitObjectId(
                                                    offset = change.position,
                                                    width = size.width.toFloat(),
                                                    height = size.height.toFloat(),
                                                    objects = objectsState.value,
                                                    days = daysState.floatValue.toDouble(),
                                                    camera = Camera(yaw.toDouble(), pitch.toDouble(), zoom.toDouble(), center),
                                                    objectFractions = objectFractionsState.value,
                                                    showAllSatellites = showAllSatellites,
                                                    visibleSatelliteIds = visibleSatIds,
                                                    stationReveal = stationReveal.toDouble(),
                                                    satelliteRevealT = satelliteRevealT.toDouble(),
                                                    orbitShellBase = orbitShellBaseState.value,
                                                )
                                                selected = if (id != null) objectsState.value.firstOrNull { it.id == id } else null
                                            }
                                        }
                                        break
                                    }
                                }
                            }
                        }
                    } else Modifier,
                )
                .then(
                    // Наведение курсора на диск Земли (глобальная карта): поднимаем earthHover,
                    // чтобы drawSpaceMap показал прицел «ENTER EARTH LOCAL MAP». Только hover,
                    // без захвата/поглощения событий — не мешает перетаскиванию и зуму.
                    if (interactive) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Exit) {
                                        earthHover = false
                                    } else {
                                        val change = event.changes.firstOrNull()
                                        earthHover = change != null && !showAllSatellites && isOverEarthDisc(
                                            pos = change.position,
                                            width = size.width,
                                            height = size.height,
                                            yaw = yaw,
                                            pitch = pitch,
                                            zoom = zoom,
                                            center = center,
                                            objects = objectsState.value,
                                            days = daysState.floatValue.toDouble(),
                                            index = objectIndexState.value,
                                        )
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
                showAllSatellites = showAllSatellites,
                satelliteTypes = settings.satelliteTypes,
                visibleSatelliteIds = visibleSatIds,
                stationReveal = stationReveal.toDouble(),
                satelliteRevealT = satelliteRevealT.toDouble(),
                orbitShellBase = settings.orbitShellBase,
                reveal = entryProgress.value,
                earthHover = earthHover,
                backgroundEffects = settings.backgroundEffects,
                bgTime = uiClock.floatValue,
                glyphAtlas = glyphAtlas,
                matrixRain = matrixRain,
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
            if (showAllSatellites) {
                // Локальная карта Земли: независимый фильтр типов спутников вместо панели траекторий.
                SatelliteFilterPanel(
                    objects = objectsState.value,
                    types = settings.satelliteTypes,
                    onChange = { newTypes -> onSettingsChange(settings.copy(satelliteTypes = newTypes)) },
                    orbitShellBase = settings.orbitShellBase,
                    onOrbitShellBaseChange = { v -> onSettingsChange(settings.copy(orbitShellBase = v)) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )
            } else {
                TrajectoryPanel(
                    types = trajectoryTypes,
                    count = trajectoryCount,
                    categories = filterCategories,
                    status = filterStatus,
                    objectPercents = objectPercents,
                    onToggleType = { k ->
                        onSettingsChange(
                            settings.copy(
                                trajectoryTypes = if (k in settings.trajectoryTypes) settings.trajectoryTypes - k else settings.trajectoryTypes + k,
                            ),
                        )
                    },
                    onCount = { onSettingsChange(settings.copy(trajectoryCount = it)) },
                    onToggleCategory = { c ->
                        onSettingsChange(
                            settings.copy(
                                filterCategories = if (c in settings.filterCategories) settings.filterCategories - c else settings.filterCategories + c,
                            ),
                        )
                    },
                    onClearCategories = { onSettingsChange(settings.copy(filterCategories = emptySet())) },
                    onStatus = { onSettingsChange(settings.copy(filterStatus = it)) },
                    onObjectPercent = { k, pct ->
                        onSettingsChange(settings.copy(objectPercents = settings.objectPercents + (k to pct)))
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )
            }
            val sel = selected
            if (sel != null) {
                InfoCard(
                    obj = sel,
                    objects = objectsState.value,
                    onOpenDetail = { onOpenState.value(sel.id) },
                    onOpenSystem = {
                        center = objectWorldPosition(sel, objectsState.value, daysState.floatValue.toDouble(), objectIndexState.value, orbitShellBaseState.value)
                        zoom = focusZoomFor(sel).toFloat()
                        pitch = 0.35f
                        yaw = 0f
                        trackingFocus = true
                    },
                    onClose = { selected = null },
                    modifier = Modifier.align(Alignment.CenterStart).padding(12.dp).widthIn(max = 340.dp),
                )
            }
            // Приглашение на локальную карту Земли: только на глобальной карте и только при
            // близком приближении к Земле (оба условия). Клик — переход на локальную карту.
            val onOpenLocal = onOpenLocalEarth
            if (onOpenLocal != null && !showAllSatellites && zoom > LOCAL_EARTH_ZOOM_THRESHOLD) {
                val earth = earthWorld(objectsState.value, daysState.floatValue.toDouble(), objectIndex)
                if ((center - earth).length() < LOCAL_EARTH_DISTANCE_THRESHOLD) {
                    LocalEarthPrompt(
                        onOpen = onOpenLocal,
                        modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
                    )
                }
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
