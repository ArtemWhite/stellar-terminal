package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.common.displayLabel
import com.artemwhite.client.adapters.driving.ui.common.label
import com.artemwhite.client.adapters.driving.ui.theme.EvaText
import com.artemwhite.client.adapters.driving.ui.theme.GitSBg
import com.artemwhite.client.adapters.driving.ui.theme.GitSBgDeep
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.GitSGreen
import com.artemwhite.client.adapters.driving.ui.theme.GitSRed
import com.artemwhite.client.adapters.driving.ui.theme.GitSTextDim
import com.artemwhite.client.adapters.driving.ui.theme.GitSViolet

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

    Box(
        modifier = modifier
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
