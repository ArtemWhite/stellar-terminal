package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary

/** Индикатор загрузки с пульсирующей полосой. */
@Composable
fun LoadingPanel(message: String = "ЗАГРУЗКА...", modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition()
    val pulse by infinite.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
    )
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlowText(text = message, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth(0.4f)
                .height(2.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = pulse)),
        )
    }
}

/** Панель ошибки с необязательной кнопкой повтора. */
@Composable
fun ErrorPanel(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f), RectangleShape)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Агрессивный скрэмбл ошибки: короткий шаг волны, красная вспышка фиксации.
        DecodeText(
            text = "ОШИБКА ДОСТУПА / ACCESS DENIED",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
            staggerMs = 18,
            flashColor = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(8.dp))
        DecodeText(
            text = message,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            startDelayMs = 120,
            staggerMs = 20,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            HudButton(text = "Повторить", onClick = onRetry, accent = EvaSecondary)
        }
    }
}

/** Заглушка «пусто». */
@Composable
fun EmptyPanel(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DecodeText(
            text = message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            staggerMs = 25,
        )
    }
}
