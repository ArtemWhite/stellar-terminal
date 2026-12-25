package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.adapters.driving.ui.theme.EvaBorder
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary
import com.artemwhite.client.adapters.driving.ui.theme.EvaSurface
import com.artemwhite.client.adapters.driving.ui.theme.EvaTextDim
import com.artemwhite.client.adapters.driving.ui.theme.GitSTextDim
import com.artemwhite.client.adapters.driving.ui.theme.HudFrame
import com.artemwhite.client.adapters.driving.ui.theme.HudGlass
import com.artemwhite.client.adapters.driving.ui.theme.HudHeaderRed

/** Рамка-панель в стиле HUD: оранжевый контур, скруглённые углы. */
@Composable
fun TerminalPanel(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .border(1.dp, EvaBorder, RoundedCornerShape(6.dp))
            .background(EvaSurface, RoundedCornerShape(6.dp)),
    ) {
        Column(Modifier.padding(12.dp)) {
            if (title != null) {
                Text(
                    text = "▸ ${title.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                    color = EvaDanger,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            content()
        }
    }
}

/** Красный заголовок-тег HUD (HELIO MAP, MISSION TIME, ENCOUNTER RADAR…). */
@Composable
fun HudHeaderTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = EvaDanger,
) {
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(3.dp))
            .border(1.dp, color, RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text.uppercase(),
            color = color,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
        )
    }
}

/** Текст с фосфорным свечением. */
@Composable
fun GlowText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    Text(
        text = text,
        color = color,
        style = style,
        modifier = modifier.shadow(
            elevation = 8.dp,
            shape = RectangleShape,
            ambientColor = color,
            spotColor = color,
        ),
    )
}

/** Цветной чип-метка (категория / статус) с индикатором-«светодиодом». */
@Composable
fun StatusChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(3.dp))
            .border(1.dp, color, RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(6.dp)
                    .background(color, CircleShape),
            )
            Text(
                text = label.uppercase(),
                color = color,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            )
        }
    }
}

/** Выбираемый фильтр-чип. */
@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .background(if (selected) color.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected) color else EvaBorder, RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = (if (selected) "● " else "") + label.uppercase(),
            color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Кнопка в стиле HUD: оранжевый контур, красный ховер. Без min-width — не ломает Row-раскладку. */
@Composable
fun HudButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = EvaSecondary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val border = if (hovered) EvaDanger else accent
    val content = if (!enabled) EvaTextDim else if (hovered) EvaDanger else accent
    val container = if (hovered) EvaDanger.copy(alpha = 0.18f) else accent.copy(alpha = 0.10f)
    Box(
        modifier = modifier
            .clip(HudButtonShape)
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, onClick = onClick)
            .border(1.dp, border, HudButtonShape)
            .background(container, HudButtonShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
            color = content,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Скошенные (срезанные) углы кнопок/чипов HUD. */
private val HudButtonShape = GenericShape { size, _ ->
    val cut = 5f
    moveTo(cut, 0f)
    lineTo(size.width - cut, 0f)
    lineTo(size.width, cut)
    lineTo(size.width, size.height - cut)
    lineTo(size.width - cut, size.height)
    lineTo(cut, size.height)
    lineTo(0f, size.height - cut)
    lineTo(0f, cut)
    close()
}

/** Контур прямоугольника со срезанными углами (для панелей HUD). */
private fun clippedCornerPath(w: Float, h: Float, cut: Float, ox: Float = 0f, oy: Float = 0f): Path {
    val l = ox
    val t = oy
    val r = ox + w
    val b = oy + h
    return Path().apply {
        moveTo(l + cut, t)
        lineTo(r - cut, t)
        lineTo(r, t + cut)
        lineTo(r, b - cut)
        lineTo(r - cut, b)
        lineTo(l + cut, b)
        lineTo(l, b - cut)
        lineTo(l, t + cut)
        close()
    }
}

/**
 * Панель HUD «Ghost in the Shell»: стеклянный прямоугольник со срезанными углами,
 * янтарной рамкой, внутренней линией с отступом, угловыми скобками и слабой диагональной
 * штриховкой. Заголовок (опционально) — красная строка с мигающей точкой LIVE.
 */
@Composable
fun HudPanel(
    header: String? = null,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier.drawBehind {
            val cut = minOf(size.minDimension * 0.10f, 14f)
            val frame = HudFrame
            // Основной контур: стекло + янтарная рамка.
            val outline = clippedCornerPath(size.width, size.height, cut)
            drawPath(outline, HudGlass)
            drawPath(outline, frame, style = Stroke(1.dp.toPx()))
            // Внутренняя линия с отступом 3dp.
            val inset = 3.dp.toPx()
            val inner = clippedCornerPath(size.width - inset * 2, size.height - inset * 2, cut, inset, inset)
            drawPath(inner, frame.copy(alpha = 0.32f), style = Stroke(1.dp.toPx()))
            // Угловые скобки у внутренних углов.
            val m = 6f
            val arm = 12f
            val w = 1.2.dp.toPx()
            drawLine(frame, Offset(m, m), Offset(m + arm, m), w)
            drawLine(frame, Offset(m, m), Offset(m, m + arm), w)
            drawLine(frame, Offset(size.width - m, m), Offset(size.width - m - arm, m), w)
            drawLine(frame, Offset(size.width - m, m), Offset(size.width - m, m + arm), w)
            drawLine(frame, Offset(m, size.height - m), Offset(m + arm, size.height - m), w)
            drawLine(frame, Offset(m, size.height - m), Offset(m, size.height - m - arm), w)
            drawLine(frame, Offset(size.width - m, size.height - m), Offset(size.width - m - arm, size.height - m), w)
            drawLine(frame, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - arm), w)
            // Слабая диагональная штриховка по стеклу.
            val hatch = frame.copy(alpha = 0.04f)
            val step = 12.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(hatch, Offset(x, 0f), Offset(x + size.height, size.height), 1f)
                x += step
            }
        },
    ) {
        Column(Modifier.padding(contentPadding)) {
            if (header != null) HudPanelHeader(header)
            content()
        }
    }
}

/** Красная строка-заголовок панели HUD с мигающей точкой LIVE и микротекстом. */
@Composable
private fun HudPanelHeader(text: String) {
    val infinite = rememberInfiniteTransition(label = "hud-header")
    val blink by infinite.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "live-blink",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "▸ ${text.uppercase()}",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            color = HudHeaderRed,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(5.dp).background(HudHeaderRed.copy(alpha = blink), CircleShape))
        Spacer(Modifier.weight(1f))
        Text(
            text = "SYS.ONLINE",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = GitSTextDim,
        )
    }
}

/** CRT-сканлайны поверх всего экрана (приглушены ради читаемости). */
@Composable
fun ScanlineOverlay(modifier: Modifier = Modifier) {
    val lineColor = Color.Black.copy(alpha = 0.10f)
    Canvas(modifier = modifier) {
        val step = 4.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
            y += step
        }
    }
}
