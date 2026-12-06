package com.shivansh.focusshield.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WarmOledColorScheme = darkColorScheme(
    primary = SoftSageGreen,
    onPrimary = Color(0xFF0E1710),
    primaryContainer = SoftSageDim,
    onPrimaryContainer = SoftSageGreen,
    secondary = MutedSkyBlue,
    onSecondary = Color(0xFF0B1620),
    secondaryContainer = MutedSkyDim,
    onSecondaryContainer = MutedSkyBlue,
    error = WarmCoral,
    onError = Color(0xFF220A0A),
    errorContainer = WarmCoralDim,
    onErrorContainer = WarmCoral,
    background = DeepCharcoal,
    onBackground = TextPrimary,
    surface = WarmSlate,
    onSurface = TextPrimary,
    surfaceVariant = WarmSlateElevated,
    onSurfaceVariant = TextSecondary,
    outline = SubtleBorder
)

@Composable
fun FocusShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WarmOledColorScheme,
        typography = FocusShieldTypography,
        content = content
    )
}
