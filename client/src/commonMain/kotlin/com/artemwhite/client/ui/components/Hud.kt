package com.artemwhite.client.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.ui.theme.EvaBorder
import com.artemwhite.client.ui.theme.EvaDanger
import com.artemwhite.client.ui.theme.EvaSecondary
import com.artemwhite.client.ui.theme.EvaSurface
import com.artemwhite.client.ui.theme.EvaTextDim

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
            .clip(RoundedCornerShape(4.dp))
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, onClick = onClick)
            .border(1.dp, border, RoundedCornerShape(4.dp))
            .background(container, RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp), color = content)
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
