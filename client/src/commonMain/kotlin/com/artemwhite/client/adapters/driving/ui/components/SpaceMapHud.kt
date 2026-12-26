package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.core.domain.satellite.DEFAULT_SATELLITE_TYPE_SETTINGS
import com.artemwhite.client.core.domain.spacemap.MarkerKind
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE_MIN
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE_MAX
import com.artemwhite.client.core.domain.spacemap.REAL_TIME_DAYS_PER_SECOND
import com.artemwhite.client.core.domain.satellite.SatelliteTypeSettings
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite.TrajectoryMode
import com.artemwhite.client.core.domain.spacemap.daysPerSecondFromSlider
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.spacemap.sliderFromDaysPerSecond
import com.artemwhite.client.core.domain.satellite.spaceObjectType
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.common.glyph
import com.artemwhite.client.adapters.driving.ui.common.label
import com.artemwhite.client.adapters.driving.ui.theme.EvaBackgroundDark
import com.artemwhite.client.adapters.driving.ui.theme.EvaBlue
import com.artemwhite.client.adapters.driving.ui.theme.EvaBorder
import com.artemwhite.client.adapters.driving.ui.theme.EvaBrown
import com.artemwhite.client.adapters.driving.ui.theme.EvaCyan
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.EvaPrimary
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary
import com.artemwhite.client.adapters.driving.ui.theme.EvaSurface
import com.artemwhite.client.adapters.driving.ui.theme.EvaText
import com.artemwhite.client.adapters.driving.ui.theme.EvaTextDim
import com.artemwhite.client.adapters.driving.ui.theme.EvaViolet
import com.artemwhite.client.adapters.driving.ui.theme.GitSBg
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.GitSGreen
import com.artemwhite.client.adapters.driving.ui.theme.GitSTextDim
import kotlin.math.round
import kotlin.math.roundToInt

/** Контролы времени: MISSION TIME — пауза, time-warp и текущая дата. */
@Composable
internal fun MissionTime(
    days: Float,
    timeScale: Float,
    paused: Boolean,
    onTogglePause: () -> Unit,
    onTimeScaleChange: (Float) -> Unit,
    onNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HudPanel(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudHeaderTag("MISSION TIME")
            Spacer(Modifier.weight(1f))
            HudButton("NOW", onClick = onNow, accent = EvaDanger)
            Spacer(Modifier.width(8.dp))
            HudButton(if (paused) "▶" else "❚❚", onClick = onTogglePause)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(
                text = elapsedLabel(days),
                style = MaterialTheme.typography.labelMedium,
                color = EvaPrimary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = speedLabel(timeScale),
                style = MaterialTheme.typography.labelMedium,
                color = EvaPrimary,
                textAlign = TextAlign.End,
            )
        }
        TimeWarpSlider(
            value = sliderFromDaysPerSecond(timeScale.toDouble()).coerceIn(0.0, 1.0).toFloat(),
            onValueChange = { t -> onTimeScaleChange(daysPerSecondFromSlider(t.toDouble()).toFloat()) },
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = utcDateLabel(days),
                style = MaterialTheme.typography.labelSmall,
                color = EvaPrimary,
                maxLines = 1,
            )
            Text(
                text = "перетаскивание — перемещение · Shift/правый клик+тянуть — вращение · колесо — масштаб · тап — выбор",
                style = MaterialTheme.typography.labelSmall,
                color = EvaTextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Легенда «SATELLITE KEY» + кнопки точного зума. */
@Composable
internal fun Legend(
    modifier: Modifier = Modifier,
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
) {
    HudPanel(modifier = modifier, contentPadding = 10.dp) {
        HudHeaderTag("SATELLITE KEY")
        Spacer(Modifier.height(8.dp))
        LegendRow(EvaPrimary, "Планеты")
        LegendRow(EvaSecondary, "Звёзды")
        LegendRow(EvaBrown, "Астероиды")
        LegendRow(EvaDanger, "Кометы")
        LegendRow(EvaBlue, "Луны")
        LegendRow(SpaceObjectType.STATION.color(), "Станции")
        LegendRow(EvaViolet, "Спутники")
        LegendRow(EvaPrimary.copy(alpha = 0.6f), "Глубокое поле")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ZoomButton("+", onZoomIn)
            ZoomButton("−", onZoomOut)
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
        Box(Modifier.size(6.dp).background(color, RoundedCornerShape(1.dp)))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = EvaText)
    }
}

@Composable
private fun ZoomButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .border(1.dp, EvaBorder, RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(label, color = EvaSecondary, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Панель TRAJECTORY: число траекторий, типы тел, фильтры отображения объектов и их
 * траекторий + процентная плотность «многочисленных» тел. Сворачиваемая (заголовок —
 * переключатель) и прокручиваемая, с ограничением по высоте/ширине, чтобы на любом
 * размере окна не вылезать за экран.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrajectoryPanel(
    types: Set<MarkerKind>,
    count: Int,
    categories: Set<ObjectCategory>,
    status: ObjectStatus?,
    objectPercents: Map<MarkerKind, Int>,
    onToggleType: (MarkerKind) -> Unit,
    onCount: (Int) -> Unit,
    onToggleCategory: (ObjectCategory) -> Unit,
    onClearCategories: () -> Unit,
    onStatus: (ObjectStatus?) -> Unit,
    onObjectPercent: (MarkerKind, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(true) }
    HudPanel(modifier = modifier.widthIn(max = 300.dp), contentPadding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudHeaderTag("TRAJECTORY")
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .clickable { expanded = !expanded }
                    .border(1.dp, EvaBorder, RoundedCornerShape(3.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(if (expanded) "—" else "+", color = EvaSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (expanded) {
            val scrollState = rememberScrollState()
            Box(
                Modifier
                    .heightIn(max = 420.dp)
                    .padding(top = 6.dp),
            ) {
                Column(
                    Modifier
                        .verticalScroll(scrollState)
                        .fillMaxWidth(),
                ) {
                    SectionLabel("ЧИСЛО ТРАЕКТОРИЙ")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        SelectChip("0", count == 0, EvaSecondary) { onCount(0) }
                        SelectChip("20", count == 20, EvaSecondary) { onCount(20) }
                        SelectChip("60", count == 60, EvaSecondary) { onCount(60) }
                        SelectChip("∞", count >= 1000, EvaSecondary) { onCount(Int.MAX_VALUE) }
                    }
                    SectionLabel("ТИПЫ ТРАЕКТОРИЙ", modifier = Modifier.padding(top = 6.dp), startDelayMs = 60)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        ToggleChip("Планеты", MarkerKind.PLANET in types) { onToggleType(MarkerKind.PLANET) }
                        ToggleChip("Астер.", MarkerKind.ASTEROID in types) { onToggleType(MarkerKind.ASTEROID) }
                        ToggleChip("Кометы", MarkerKind.COMET in types) { onToggleType(MarkerKind.COMET) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                        ToggleChip("Спутники", MarkerKind.SATELLITE in types) { onToggleType(MarkerKind.SATELLITE) }
                        ToggleChip("Луны", MarkerKind.MOON in types) { onToggleType(MarkerKind.MOON) }
                    }
                    SectionLabel("ОБЪЕКТЫ", modifier = Modifier.padding(top = 6.dp), startDelayMs = 120)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        SelectChip("Все", categories.isEmpty(), EvaCyan) { onClearCategories() }
                        ObjectCategory.entries.forEach { c ->
                            SelectChip(c.label(), c in categories, EvaCyan) { onToggleCategory(c) }
                        }
                    }
                    SectionLabel("СТАТУС", modifier = Modifier.padding(top = 6.dp), startDelayMs = 180)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        SelectChip("Все", status == null, EvaCyan) { onStatus(null) }
                        SelectChip("Активен", status == ObjectStatus.ACTIVE, EvaCyan) { onStatus(ObjectStatus.ACTIVE) }
                        SelectChip("Неактивен", status == ObjectStatus.INACTIVE, EvaCyan) { onStatus(ObjectStatus.INACTIVE) }
                        SelectChip("Сошёл", status == ObjectStatus.DECAYED, EvaCyan) { onStatus(ObjectStatus.DECAYED) }
                        SelectChip("Устарели", status == ObjectStatus.STALE, EvaCyan) { onStatus(ObjectStatus.STALE) }
                    }
                    PercentSlider("АСТЕРОИДЫ", objectPercents[MarkerKind.ASTEROID] ?: 100, EvaBrown, { onObjectPercent(MarkerKind.ASTEROID, it) }, modifier = Modifier.padding(top = 8.dp))
                    PercentSlider("КОМЕТЫ", objectPercents[MarkerKind.COMET] ?: 100, EvaDanger, { onObjectPercent(MarkerKind.COMET, it) }, modifier = Modifier.padding(top = 6.dp))
                    PercentSlider("ЛУНЫ", objectPercents[MarkerKind.MOON] ?: 100, EvaBlue, { onObjectPercent(MarkerKind.MOON, it) }, modifier = Modifier.padding(top = 6.dp))
                }

                // Видимый скроллбар справа, когда контент панели выше лимита и прокручивается.
                if (scrollState.maxValue > 0) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(4.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .drawBehind {
                                val max = scrollState.maxValue.toFloat()
                                val trackH = size.height
                                if (max <= 0f || trackH <= 0f) return@drawBehind
                                val thumbH = (trackH * trackH / (trackH + max)).coerceAtLeast(20f)
                                val travel = (trackH - thumbH).coerceAtLeast(0f)
                                val off = (scrollState.value.toFloat() / max) * travel
                                drawRoundRect(
                                    color = EvaBorder.copy(alpha = 0.35f),
                                    size = Size(size.width, trackH),
                                    cornerRadius = CornerRadius(2.dp.toPx()),
                                )
                                drawRoundRect(
                                    color = EvaSecondary.copy(alpha = 0.75f),
                                    topLeft = Offset(0f, off),
                                    size = Size(size.width, thumbH),
                                    cornerRadius = CornerRadius(2.dp.toPx()),
                                )
                            },
                    )
                }
            }
        }
    }
}

/**
 * Процентный слайдер плотности объектов (0–100%) — собственный, без Material3 `Slider`
 * (см. TimeWarpSlider: `requiredSizeIn` падает в узкой строке). Двигается в реальном
 * времени и сразу пересчитывает, сколько «многочисленных» тел отображать.
 */
@Composable
private fun PercentSlider(
    label: String,
    value: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = (value / 100f).coerceIn(0f, 1f)
    // pointerInput(Unit) ниже не перезапускается при рекомпозиции, поэтому держим
    // актуальную ссылку на колбэк, чтобы слайдер не захватывал устаревший снимок
    // настроек (иначе перетаскивание одного слайдера «откатывает» соседние).
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(label, startDelayMs = 240)
            Spacer(Modifier.weight(1f))
            Text("${value.coerceIn(0, 100)}%", style = MaterialTheme.typography.labelSmall, color = accent, textAlign = TextAlign.End)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .padding(top = 2.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat()
                        fun frac(pos: Offset) = if (w <= 0f) 0f else (pos.x / w).coerceIn(0f, 1f)
                        currentOnValueChange((frac(down.position) * 100f).roundToInt())
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            currentOnValueChange((frac(change.position) * 100f).roundToInt())
                            change.consume()
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(EvaBorder.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
            Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(accent, RoundedCornerShape(2.dp)))
            Box(Modifier.fillMaxWidth(fraction).height(24.dp), contentAlignment = Alignment.CenterEnd) {
                DiamondThumb(accent)
            }
        }
    }
}

/**
 * Собственный слайдер времени (без Material3 `Slider`): Material3 использует
 * `requiredSizeIn`, который падает с «maxWidth must be >= minWidth» в узкой
 * строке. Простой Box-слайдер не навязывает минимальную ширину.
 */
@Composable
private fun TimeWarpSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = value.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(24.dp)
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    fun frac(pos: Offset) = if (w <= 0f) 0f else (pos.x / w).coerceIn(0f, 1f)
                    onValueChange(frac(down.position))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        onValueChange(frac(change.position))
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Трек.
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(EvaBorder.copy(alpha = 0.5f), RoundedCornerShape(2.dp)),
        )
        // Заполненная часть.
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .background(EvaPrimary, RoundedCornerShape(2.dp)),
        )
        // Бегунок на правом краю заполненной части.
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(24.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            DiamondThumb(EvaPrimary)
        }
    }
}

/** Название группы фильтров: короткий вариант эффекта расшифровки (250–400 мс). */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier, startDelayMs: Int = 0) {
    DecodeText(
        text = text,
        color = EvaTextDim,
        style = MaterialTheme.typography.labelSmall,
        staggerMs = 25,
        startDelayMs = startDelayMs,
        modifier = modifier,
    )
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = if (on) EvaSecondary else EvaTextDim
    Box(
        Modifier
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .background(if (on) c.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (on) c else EvaBorder.copy(alpha = 0.4f), RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label.uppercase(),
            color = if (on) c else EvaTextDim,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Плавающая карточка объекта: оранжевая рамка, «расшифровка» текста при появлении. */
@Composable
internal fun InfoCard(
    obj: SpaceObject,
    objects: List<SpaceObject>,
    onOpenDetail: () -> Unit,
    onOpenSystem: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    occluded: Boolean = false,
) {
    // «Включение голограммы»: карточка проявляется коротким фейдом + подъёмом.
    val reveal = remember(obj.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(obj.id) {
        reveal.floatValue = 0f
        val start = withFrameNanos { it }
        var done = false
        while (!done) {
            withFrameNanos { now ->
                val t = ((now - start) / 240_000_000.0).coerceIn(0.0, 1.0)
                reveal.floatValue = t.toFloat()
                if (t >= 1.0) done = true
            }
        }
    }

    // Тап по карточке мгновенно раскрывает текст; повторное открытие — вдвое быстрее.
    var skipped by remember(obj.id) { mutableStateOf(false) }
    val repeat = remember(obj.id) { !decodedOnce.add(obj.id) }
    val speedFactor = if (repeat) 2f else 1f
    var decodeProgress by remember(obj.id) { mutableStateOf(0f) }
    val granted = decodeProgress >= 1f

    Box(
        modifier = modifier
            .border(1.dp, EvaBorder, RoundedCornerShape(6.dp))
            .background(EvaSurface.copy(alpha = 0.94f), RoundedCornerShape(6.dp))
            .alpha(reveal.floatValue)
            .clickable { skipped = true }
            .padding(12.dp),
    ) {
        Column {
            DecodeProgressBar(
                progress = decodeProgress,
                granted = granted,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                HudHeaderTag("▸ ${obj.category.label()}")
                Spacer(Modifier.width(8.dp))
                // Название декодируется первым и задаёт прогресс «взлома».
                DecodeText(
                    text = obj.name,
                    color = EvaPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    key = obj.id,
                    staggerMs = 45,
                    speedFactor = speedFactor,
                    skip = skipped,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onProgress = { decodeProgress = it },
                )
                Box(
                    modifier = Modifier
                        .border(1.dp, EvaDanger, RoundedCornerShape(3.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text("✕", color = EvaDanger, style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Поля раскрываются каскадом сверху вниз (80–120 мс между строками).
            InfoRow("CLASS", obj.category.label(), EvaText, startDelayMs = 200, speedFactor = speedFactor, skip = skipped)
            // Статус — последним и с красной вспышкой в момент фиксации.
            InfoRow("STATUS", obj.status.label(), obj.status.color(), startDelayMs = 340, speedFactor = speedFactor, skip = skipped, flashColor = EvaDanger)
            // Спутник за непрозрачным телом Земли — помечаем, что он сейчас не виден.
            if (occluded) {
                InfoRow("VISIBILITY", "ЗА ПЛАНЕТОЙ", EvaDanger, startDelayMs = 470, speedFactor = speedFactor, skip = skipped, flashColor = EvaDanger)
            }
            if (obj.category == ObjectCategory.ASTEROID || obj.category == ObjectCategory.COMET) {
                InfoRow("SENTRY WATCH", "MONITORED", EvaDanger, startDelayMs = 460, speedFactor = speedFactor, skip = skipped, flashColor = EvaDanger)
            }
            // Спутник без орбитальных элементов — процедурная орбита («оценка»).
            if (obj.category == ObjectCategory.SATELLITE && obj.orbitalElements == null) {
                InfoRow("ORBIT", "ОЦЕНКА · SIM", EvaViolet, startDelayMs = 470, speedFactor = speedFactor, skip = skipped)
            }

            val el = obj.orbitalElements
            if (el != null) {
                Spacer(Modifier.height(4.dp))
                InfoDivider()
                InfoRow("SUN-ORBIT", "${fmt(el.semiMajorAxisAu)} а.е.", EvaPrimary, startDelayMs = 580, speedFactor = speedFactor, skip = skipped)
                InfoRow("ECCENTRICITY", fmt(el.eccentricity), EvaPrimary, startDelayMs = 680, speedFactor = speedFactor, skip = skipped)
                InfoRow("INCLINATION", "${fmt(el.inclinationDeg)}°", EvaPrimary, startDelayMs = 780, speedFactor = speedFactor, skip = skipped)
                InfoRow("PERIOD", "${fmt(el.periodDays)} сут", EvaPrimary, startDelayMs = 880, speedFactor = speedFactor, skip = skipped)
            }

            Spacer(Modifier.height(4.dp))
            InfoDivider()
            InfoRow("SOURCE", sourceLabel(obj), EvaTextDim, startDelayMs = 980, speedFactor = speedFactor, skip = skipped)

            if (obj.description.isNotBlank()) {
                DecodeText(
                    text = obj.description,
                    color = EvaTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    key = obj.id + ":desc",
                    startDelayMs = 1080,
                    staggerMs = 30,
                    speedFactor = speedFactor,
                    skip = skipped,
                    modifier = Modifier.padding(top = 8.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudButton("Подробнее", onClick = onOpenDetail)
                val hasMoons = objects.any { it.parentObjectId == obj.id && it.category == ObjectCategory.MOON }
                if (hasMoons) {
                    HudButton("Открыть систему", onClick = onOpenSystem)
                }
            }
        }
    }
}

/** Идентификаторы объектов, уже «взломанных» за сессию — для ускоренного повторного открытия. */
private val decodedOnce = mutableSetOf<String>()

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color,
    startDelayMs: Int = 0,
    speedFactor: Float = 1f,
    skip: Boolean = false,
    flashColor: Color = DecodeFlash,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = EvaTextDim,
            modifier = Modifier.weight(1f),
        )
        DecodeText(
            text = value,
            color = valueColor,
            style = MaterialTheme.typography.labelSmall,
            key = value,
            startDelayMs = startDelayMs,
            speedFactor = speedFactor,
            skip = skip,
            flashColor = flashColor,
        )
    }
}

@Composable
private fun InfoDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(EvaBorder.copy(alpha = 0.35f)))
}

private fun elapsedLabel(days: Float): String = "T+${days.toLong()} дн"

private fun speedLabel(daysPerSecond: Float): String {
    val d = daysPerSecond.toDouble()
    if (d <= REAL_TIME_DAYS_PER_SECOND * 2.0) return "реальное время"
    val v = if (d >= 1.0) round(d * 10.0) / 10.0 else round(d * 1000.0) / 1000.0
    return "$v дн/с"
}

private fun fmt(v: Double?): String =
    v?.let { val r = round(it * 1000.0) / 1000.0; "$r" } ?: "—"

private fun sourceLabel(obj: SpaceObject): String = when (obj.sourceType.name) {
    "NASA_NEOWS" -> "JPL CNEOS · NASA SENTRY"
    "NASA_SBDB" -> "JPL SBDB"
    "CELESTRAK" -> "CelesTrak"
    "SIMBAD" -> "SIMBAD"
    "NASA_HORIZONS" -> "JPL Horizons"
    "NASA_EXOPLANET" -> "NASA Exoplanet Archive"
    "MANUAL" -> "Ручной ввод"
    else -> obj.sourceType.name.replace('_', ' ')
}

// --- UTC-дата: J2000.0 + прошедшие модельные сутки (чистый алгоритм, без java.time) ---

private const val J2000_DAYS_SINCE_UNIX = 10957L // 2000-01-01

/** Календарная дата (year, month, day) из числа дней от 1970-01-01 (алгоритм Хиннанта). */
private fun civilFromDays(z: Long): Triple<Int, Int, Int> {
    val zz = z + 719468
    val era = if (zz >= 0) zz else zz - 146096
    val doe = zz - era / 146097 * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era / 146097 * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = mp + if (mp < 10) 3 else -9
    return Triple((y + if (m <= 2) 1 else 0).toInt(), m.toInt(), d.toInt())
}

private fun Int.pad2(): String = if (this < 10) "0$this" else "$this"

private fun utcDateLabel(days: Float): String {
    val whole = days.toLong()
    val (y, m, d) = civilFromDays(J2000_DAYS_SINCE_UNIX + whole)
    val frac = (days - whole).coerceIn(0f, 0.9999f)
    val secs = (frac * 86400f).toInt()
    val hh = secs / 3600
    val mm = (secs % 3600) / 60
    val ss = secs % 60
    return "$y-${m.pad2()}-${d.pad2()} ${hh.pad2()}:${mm.pad2()}:${ss.pad2()} UTC"
}

/**
 * Плавающая панель-приглашение переключиться на локальную карту Земли, в стиле
 * Ghost in the Shell: неоновый заголовок, японский подзаголовок и призыв к действию.
 * Показывается на глобальной карте при приближении к Земле; клик — переход.
 */
@Composable
internal fun LocalEarthPrompt(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val border = if (hovered) GitSGreen else GitSCyan.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .clickable(interactionSource = interactionSource, indication = null, onClick = onOpen)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .background(if (hovered) GitSBg.copy(alpha = 0.95f) else GitSBg.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column {
            Text(
                text = "ЛОКАЛЬНАЯ КАРТА ЗЕМЛИ",
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp, fontFamily = FontFamily.Monospace),
                color = GitSGreen,
            )
            Text(
                text = "軌道監視 // EARTH LOCAL VIEW",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp, fontFamily = FontFamily.Monospace),
                color = GitSCyan,
                modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (hovered) "▶ ПЕРЕКЛЮЧИТЬСЯ" else "▸ ОТКРЫТЬ ЛОКАЛЬНУЮ КАРТУ",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontFamily = FontFamily.Monospace),
                color = if (hovered) GitSGreen else GitSTextDim,
            )
        }
    }
}

// --- ФИЛЬТР СПУТНИКОВ (локальная карта Земли) ---

/**
 * Панель независимых фильтров типов спутников для локальной карты Земли. Каждый тип —
 * полностью автономен: свой флажок, счётчик «показано/доступно» с «барабанной»
 * анимацией, слайдер числа объектов (0..доступно), режим траектории, длина хвоста,
 * прозрачность линии и локальный сброс. Красный заголовок, оранжевая рамка
 * (стиль Ghost in the Shell). Глобальные кнопки — скрыть/показать/сбросить всё сразу.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SatelliteFilterPanel(
    objects: List<SpaceObject>,
    types: Map<SpaceObjectType, SatelliteTypeSettings>,
    onChange: (Map<SpaceObjectType, SatelliteTypeSettings>) -> Unit,
    orbitShellBase: Double,
    onOrbitShellBaseChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Доступное число объектов каждого типа (не зависит от слайдеров).
    val available = remember(objects) {
        SpaceObjectType.entries.associateWith { t ->
            objects.count { it.category == ObjectCategory.SATELLITE && it.spaceObjectType() == t }
        }
    }

    var expanded by remember { mutableStateOf(true) }
    HudPanel(modifier = modifier.widthIn(max = 320.dp), contentPadding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudHeaderTag("SATELLITE FILTER")
            Spacer(Modifier.width(6.dp))
            Text(
                text = "ФИЛЬТР СПУТНИКОВ",
                style = MaterialTheme.typography.labelSmall,
                color = EvaTextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .clickable { expanded = !expanded }
                    .border(1.dp, EvaBorder, RoundedCornerShape(3.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(if (expanded) "—" else "+", color = EvaSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (expanded) {
            // Глобальные действия: скрыть/показать/сбросить все типы сразу.
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 8.dp)) {
                HudButton("Скрыть все", onClick = { onChange(types.mapValues { it.value.copy(visible = false) }) })
                HudButton("Показать все", onClick = { onChange(types.mapValues { it.value.copy(visible = true) }) })
                HudButton("Сброс", onClick = { onChange(DEFAULT_SATELLITE_TYPE_SETTINGS) })
            }

            // Плотность орбит у поверхности (глобальная настройка ближних спутников).
            SectionLabel("ПЛОТНОСТЬ ОРБИТ", modifier = Modifier.padding(top = 8.dp))
            OrbitShellControl(
                value = orbitShellBase,
                onChange = onOrbitShellBaseChange,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )

            val scrollState = rememberScrollState()
            Box(
                Modifier
                    .heightIn(max = 440.dp)
                    .padding(top = 6.dp),
            ) {
                Column(
                    Modifier
                        .verticalScroll(scrollState)
                        .fillMaxWidth(),
                ) {
                    SpaceObjectType.entries.forEach { type ->
                        SatelliteTypeRow(
                            type = type,
                            settings = types[type] ?: SatelliteTypeSettings(),
                            available = available[type] ?: 0,
                            onChange = { s -> onChange(types + (type to s)) },
                        )
                    }
                }

                // Тонкий неоновый скроллбар (фосфорно-зелёный) при переполнении панели.
                if (scrollState.maxValue > 0) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(4.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .drawBehind {
                                val max = scrollState.maxValue.toFloat()
                                val trackH = size.height
                                if (max <= 0f || trackH <= 0f) return@drawBehind
                                val thumbH = (trackH * trackH / (trackH + max)).coerceAtLeast(20f)
                                val travel = (trackH - thumbH).coerceAtLeast(0f)
                                val off = (scrollState.value.toFloat() / max) * travel
                                drawRoundRect(
                                    color = GitSGreen.copy(alpha = 0.22f),
                                    size = Size(size.width, trackH),
                                    cornerRadius = CornerRadius(2.dp.toPx()),
                                )
                                drawRoundRect(
                                    color = GitSGreen.copy(alpha = 0.85f),
                                    topLeft = Offset(0f, off),
                                    size = Size(size.width, thumbH),
                                    cornerRadius = CornerRadius(2.dp.toPx()),
                                )
                            },
                    )
                }
            }
        }
    }
}

/** Слайдер плотности орбит у поверхности: ORBIT_SHELL_BASE ∈ [1.0, 3.0], шаг непрерывный. */
@Composable
private fun OrbitShellControl(
    value: Double,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val span = ORBIT_SHELL_BASE_MAX - ORBIT_SHELL_BASE_MIN
    val fraction = ((value - ORBIT_SHELL_BASE_MIN) / span).toFloat()
    val display = (value * 100).roundToInt() / 100.0
    Column(modifier) {
        HudSlider(
            fraction = fraction.coerceIn(0f, 1f),
            accent = EvaCyan,
            onFractionChange = { f -> onChange(ORBIT_SHELL_BASE_MIN + f * span) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        ) {
            Text("1.0", style = MaterialTheme.typography.labelSmall, color = EvaTextDim)
            Text("×$display", style = MaterialTheme.typography.labelSmall, color = EvaCyan)
            Text("3.0", style = MaterialTheme.typography.labelSmall, color = EvaTextDim)
        }
    }
}

/** Строка фильтра одного типа спутников: полностью независима от других типов. */
@Composable
private fun SatelliteTypeRow(
    type: SpaceObjectType,
    settings: SatelliteTypeSettings,
    available: Int,
    onChange: (SatelliteTypeSettings) -> Unit,
) {
    val color = type.color()
    val shown = if (!settings.visible) 0 else minOf(available, settings.count.coerceAtLeast(0))
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
            .padding(8.dp),
    ) {
        // Шапка: флажок, глиф-силуэт, название и счётчик «показано/доступно».
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudCheckbox(checked = settings.visible, color = color) {
                onChange(settings.copy(visible = !settings.visible))
            }
            Spacer(Modifier.width(6.dp))
            Text(type.glyph(), color = color, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(6.dp))
            Text(
                text = type.label(),
                color = color,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            DrumCounter(target = shown, color = color)
            Text(" / $available", style = MaterialTheme.typography.labelSmall, color = EvaTextDim)
            Spacer(Modifier.width(6.dp))
            HudButton("Сброс", onClick = { onChange(SatelliteTypeSettings()) })
        }

        // Слайдер числа объектов 0..доступно.
        val fraction = if (available <= 0) 0f else (settings.count.toFloat() / available).coerceIn(0f, 1f)
        HudSlider(
            fraction = fraction,
            accent = color,
            enabled = settings.visible && available > 0,
            onFractionChange = { f -> onChange(settings.copy(count = (f * available).roundToInt())) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 2.dp)) {
            MiniButton("MIN") { onChange(settings.copy(count = 0)) }
            MiniButton("25%") { onChange(settings.copy(count = (available * 0.25f).roundToInt())) }
            MiniButton("50%") { onChange(settings.copy(count = (available * 0.5f).roundToInt())) }
            MiniButton("MAX") { onChange(settings.copy(count = available)) }
        }

        // Режим траектории (сегментированный переключатель).
        SectionLabel("ТРАЕКТОРИЯ", modifier = Modifier.padding(top = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
            TrajectoryMode.entries.forEach { m ->
                SelectChip(modeLabel(m), settings.trajectoryMode == m, color) {
                    onChange(settings.copy(trajectoryMode = m))
                }
            }
        }

        // Длина хвоста и прозрачность линии (активны при любом режиме кроме НЕТ).
        val trajEnabled = settings.trajectoryMode != TrajectoryMode.NONE
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text("ХВОСТ", style = MaterialTheme.typography.labelSmall, color = EvaTextDim)
            Spacer(Modifier.width(6.dp))
            HudSlider(
                fraction = (settings.tailLength / 64f).coerceIn(0f, 1f),
                accent = color,
                enabled = trajEnabled,
                onFractionChange = { f -> onChange(settings.copy(tailLength = (f * 64f).roundToInt())) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text("${settings.tailLength}", style = MaterialTheme.typography.labelSmall, color = color, textAlign = TextAlign.End)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text("ЛИНИЯ", style = MaterialTheme.typography.labelSmall, color = EvaTextDim)
            Spacer(Modifier.width(6.dp))
            HudSlider(
                fraction = settings.lineOpacity.coerceIn(0f, 1f),
                accent = color,
                enabled = trajEnabled,
                onFractionChange = { f -> onChange(settings.copy(lineOpacity = f.coerceIn(0f, 1f))) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text("${(settings.lineOpacity * 100f).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = color, textAlign = TextAlign.End)
        }
    }
}

/** Флажок HUD: маленький квадрат с галочкой, рамка в цвет типа. */
@Composable
private fun HudCheckbox(checked: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(16.dp)
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .border(1.dp, if (checked) color else EvaBorder, RoundedCornerShape(3.dp))
            .background(if (checked) color.copy(alpha = 0.22f) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Text("✓", color = color, style = MaterialTheme.typography.labelSmall)
    }
}

/** Ромбовидный бегунок слайдера (вместо круглого) — стиль Ghost in the Shell. */
@Composable
private fun DiamondThumb(color: Color, size: Dp = 11.dp) {
    Box(
        Modifier
            .size(size)
            .drawBehind {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val r = this.size.minDimension / 2f
                val p = Path().apply {
                    moveTo(c.x, c.y - r)
                    lineTo(c.x + r, c.y)
                    lineTo(c.x, c.y + r)
                    lineTo(c.x - r, c.y)
                    close()
                }
                drawPath(p, color)
            },
    )
}

/**
 * Собственный слайдер-доля (0..1) без Material3 `Slider` (см. TimeWarpSlider): обычный
 * Box-слайдер не навязывает минимальную ширину и безопасен в узких строках.
 */
@Composable
private fun HudSlider(
    fraction: Float,
    accent: Color,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val f = fraction.coerceIn(0f, 1f)
    // pointerInput(enabled) перезапускается только при смене enabled, а не при
    // изменении настроек; держим актуальный колбэк, чтобы слайдеры типов спутников
    // не захватывали устаревший снимок и не «откатывали» друг друга.
    val currentOnFractionChange by rememberUpdatedState(onFractionChange)
    Box(
        modifier = modifier
            .height(24.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    fun frac(pos: Offset) = if (w <= 0f) 0f else (pos.x / w).coerceIn(0f, 1f)
                    currentOnFractionChange(frac(down.position))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        currentOnFractionChange(frac(change.position))
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(EvaBorder.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
        Box(Modifier.fillMaxWidth(f).height(4.dp).background(accent, RoundedCornerShape(2.dp)))
        Box(Modifier.fillMaxWidth(f).height(24.dp), contentAlignment = Alignment.CenterEnd) {
            DiamondThumb(accent)
        }
    }
}

/** «Барабанный» счётчик: плавно догоняет целевое значение (эффект прокрутки цифр). */
@Composable
private fun DrumCounter(target: Int, color: Color) {
    var value by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (value == target) return@LaunchedEffect
        val start = value
        val startNs = withFrameNanos { it }
        val durationNs = 260_000_000L
        var done = false
        while (!done) {
            withFrameNanos { now ->
                val t = ((now - startNs).toDouble() / durationNs).coerceIn(0.0, 1.0)
                val eased = 1.0 - (1.0 - t) * (1.0 - t)
                value = (start + (target - start) * eased).roundToInt()
                if (t >= 1.0) done = true
            }
        }
    }
    Text("$value", style = MaterialTheme.typography.labelSmall, color = color)
}

/** Компактная кнопка-ярлык (MIN/25%/50%/MAX) — меньше, чем HudButton. */
@Composable
private fun MiniButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .border(1.dp, EvaBorder.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = EvaTextDim)
    }
}

/** Подпись режима траектории (сегментированный переключатель). */
private fun modeLabel(mode: TrajectoryMode): String = when (mode) {
    TrajectoryMode.NONE -> "Нет"
    TrajectoryMode.TAIL -> "Хвост"
    TrajectoryMode.FULL_ORBIT -> "Полная орбита"
    TrajectoryMode.SELECTED_ONLY -> "Только выбранные"
}
