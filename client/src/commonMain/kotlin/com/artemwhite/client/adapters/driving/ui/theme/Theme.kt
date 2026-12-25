package com.artemwhite.client.adapters.driving.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val EvaColorScheme = darkColorScheme(
    primary = EvaPrimary,
    onPrimary = EvaBackgroundDark,
    primaryContainer = EvaPrimaryDim,
    onPrimaryContainer = EvaBackgroundDark,
    secondary = EvaSecondary,
    onSecondary = EvaBackgroundDark,
    tertiary = EvaAccent,
    onTertiary = EvaBackgroundDark,
    background = EvaBackground,
    onBackground = EvaText,
    surface = EvaSurface,
    onSurface = EvaText,
    surfaceVariant = EvaSurfaceRaised,
    onSurfaceVariant = EvaTextDim,
    error = EvaDanger,
    onError = EvaBackgroundDark,
    errorContainer = EvaDangerContainer,
    onErrorContainer = EvaText,
    outline = EvaBorder,
    outlineVariant = EvaTextDim,
)

/** Тема OrbitWatch — тёмный Евангелион-терминал. */
@Composable
fun OrbitWatchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EvaColorScheme,
        typography = EvaTypography,
        content = content,
    )
}
