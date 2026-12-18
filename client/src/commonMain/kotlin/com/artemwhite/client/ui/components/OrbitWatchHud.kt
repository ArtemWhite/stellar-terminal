package com.artemwhite.client.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.data.deterministicUnitVector
import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.ui.common.color
import com.artemwhite.client.ui.common.displayLabel
import com.artemwhite.client.ui.common.label
import com.artemwhite.client.ui.theme.EvaText
import com.artemwhite.client.ui.theme.GitSBg
import com.artemwhite.client.ui.theme.GitSBgDeep
import com.artemwhite.client.ui.theme.GitSCyan
import com.artemwhite.client.ui.theme.GitSGreen
import com.artemwhite.client.ui.theme.GitSRed
import com.artemwhite.client.ui.theme.GitSTextDim
import com.artemwhite.client.ui.theme.GitSViolet
import kotlinx.coroutines.delay
import kotlin.math.min

/** Глиф-иконка категории (гештальт: свой знак — свой цвет — свой тип). */
fun gitSCategoryGlyph(category: ObjectCategory): String = when (category) {
    ObjectCategory.SATELLITE -> "◆"
    ObjectCategory.STAR -> "✦"
    ObjectCategory.PLANET -> "◉"
    ObjectCategory.MOON -> "◗"
    ObjectCategory.ASTEROID -> "◈"
    ObjectCategory.COMET -> "☄"
    ObjectCategory.EXOPLANET -> "⊚"
    ObjectCategory.NEBULA -> "≋"
    ObjectCategory.GALAXY -> "◍"
}

/**
 * Фон «Ghost in the Shell»: градиент ночного города, вайрфрейм-сетка,
 * цифровой дождь (4–6 % непрозрачности) и призрачный вайрфрейм-водяной знак.
 */
@Composable
fun OrbitWatchBackground(modifier: Modifier = Modifier) {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1_000_000_000.0
                    phase.floatValue = (phase.floatValue + dt.toFloat()) % 1000f
                }
                last = now
            }
        }
    }

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            // 1) Вертикальный градиент фона.
            drawRect(Brush.verticalGradient(listOf(GitSBgDeep, GitSBg)))

            // 2) Вайрфрейм-сетка.
            val step = 48.dp.toPx()
            val grid = GitSCyan.copy(alpha = 0.05f)
            var x = 0f
            while (x < size.width) {
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                y += step
            }

            // 3) Цифровой дождь: падающие «столбцы» на 4–6 % непрозрачности.
            val cols = 40
            for (i in 0 until cols) {
                val (ux, _, uz) = deterministicUnitVector("rain$i")
                val colX = (0.5 + 0.5 * ux) * size.width
                val s = ((uz + 1.0) / 2.0).toFloat() // 0..1
                val speed = 60f + 160f * s
                val len = 24f + 96f * s
                val head = (phase.floatValue * speed + i * 53f) % (size.height + len) - len
                val c = if (i % 3 == 0) GitSGreen.copy(alpha = 0.05f) else GitSCyan.copy(alpha = 0.04f)
                drawLine(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, c, Color.Transparent)),
                    start = Offset(colX.toFloat(), head),
                    end = Offset(colX.toFloat(), head + len),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }

        // 4) Призрачный вайрфрейм-водяной знак — концентрические кольца-«диагностика».
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.42f
            drawCircle(GitSViolet.copy(alpha = 0.06f), r, center, style = Stroke(1.5.dp.toPx()))
            drawCircle(GitSViolet.copy(alpha = 0.04f), r * 1.28f, center, style = Stroke(1.dp.toPx()))
            drawCircle(GitSViolet.copy(alpha = 0.03f), r * 0.74f, center, style = Stroke(1.dp.toPx()))
        }
    }
}

/** Логотип с хроматической аберрацией: смещённые красная и циановая копии под зелёным. */
@Composable
fun ChromaticLogo(text: String, modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(
            text = text,
            color = GitSRed.copy(alpha = 0.55f),
            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 3.sp),
            modifier = Modifier.offset(x = 3.dp),
        )
        Text(
            text = text,
            color = GitSCyan.copy(alpha = 0.55f),
            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 3.sp),
            modifier = Modifier.offset(x = (-3).dp),
        )
        GlowText(
            text = text,
            color = GitSGreen,
            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 3.sp),
        )
    }
}

/** Загрузочная заставка «ORBITWATCH» (peak-end): прогресс → плавное растворение. */
@Composable
fun BootSequence(onDone: () -> Unit, modifier: Modifier = Modifier) {
    var progress by remember { mutableFloatStateOf(0f) }
    var alpha by remember { mutableFloatStateOf(1f) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (progress < 1f) {
            withFrameNanos { now ->
                progress = (((now - start) / 1_000_000_000.0) / 1.1).toFloat().coerceIn(0f, 1f)
            }
        }
        val fade = withFrameNanos { it }
        while (alpha > 0f) {
            withFrameNanos { now ->
                alpha = (1.0 - (now - fade) / 300_000_000.0).toFloat().coerceIn(0f, 1f)
            }
        }
        finished = true
        onDone()
    }

    if (finished) return

    Box(modifier.background(GitSBgDeep).alpha(alpha)) {
        Column(Modifier.align(Alignment.Center)) {
            ChromaticLogo("ORBITWATCH")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "軌道監視 // ORBITAL SURVEILLANCE",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.sp),
                color = GitSViolet,
            )
            Spacer(Modifier.height(22.dp))
            Box(
                Modifier
                    .width(240.dp)
                    .height(2.dp)
                    .background(GitSCyan.copy(alpha = 0.2f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(2.dp)
                        .background(GitSGreen),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "INITIALIZING SYSTEMS… ${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = GitSTextDim,
            )
        }
    }
}

/**
 * Карточка-«досье» объекта в духе Ghost in the Shell: равномерная рамка,
 * типовая цветовая полоса + индекс, глиф, неоновое имя, бейджи статуса,
 * сенсорная строка и «▶ ВОЙТИ В ОБЪЕКТ» при наведении.
 */
@Composable
fun DossierCard(
    obj: SpaceObject,
    index: Int,
    hero: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val catColor = obj.category.color()
    val glyph = gitSCategoryGlyph(obj.category)

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    // Быстрое поступенчатое появление — только для видимых элементов LazyColumn,
    // чтобы при прокрутке вниз карточки не «догоняли» взгляд.
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(min(index, 3) * 15L); revealed = true }
    val reveal by animateFloatAsState(if (revealed) 1f else 0f, animationSpec = tween(120))

    Box(
        modifier = modifier
            .offset(y = ((1f - reveal) * 12f).dp)
            .alpha(reveal)
            .fillMaxWidth()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .border(1.dp, GitSCyan.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .background(
                if (hovered || hero) GitSBg.copy(alpha = 0.92f) else GitSBgDeep.copy(alpha = 0.62f),
                RoundedCornerShape(4.dp),
            ),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Индекс-«номер досье».
                Text(
                    text = index.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelMedium,
                    color = GitSTextDim,
                )
                Spacer(Modifier.width(10.dp))
                // Типовая цветовая полоса.
                Box(
                    Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .background(catColor.copy(alpha = 0.9f)),
                )
                Spacer(Modifier.width(10.dp))
                Text(glyph, color = catColor, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = obj.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (hero) GitSGreen else EvaText,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                StatusChip(obj.status.label(), obj.status.color())
                Spacer(Modifier.width(6.dp))
                StatusChip(obj.category.displayLabel(obj.subcategory), catColor)
            }

            if (obj.description.isNotBlank()) {
                Text(
                    text = obj.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GitSTextDim,
                    modifier = Modifier.padding(top = 6.dp, start = 33.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(8.dp))

            // Сенсорная строка: затухающая линия + источник + приглашение войти.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔▔",
                    color = catColor.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "SRC ${obj.sourceType.name.replace('_', '.')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GitSTextDim,
                )
                Spacer(Modifier.weight(1f))
                if (hovered || hero) {
                    Text(
                        text = "▶ ВОЙТИ В ОБЪЕКТ",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = GitSGreen,
                    )
                }
            }
        }
    }
}
