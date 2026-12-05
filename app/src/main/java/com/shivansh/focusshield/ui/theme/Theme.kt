package com.shivansh.focusshield.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AmoledColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = Color.Black,
    primaryContainer = NeonGreenDim,
    onPrimaryContainer = NeonGreen,
    secondary = ElectricCyan,
    onSecondary = Color.Black,
    secondaryContainer = ElectricCyanDim,
    onSecondaryContainer = ElectricCyan,
    tertiary = AmberAlert,
    onTertiary = Color.Black,
    error = CrimsonWarning,
    onError = Color.White,
    errorContainer = CrimsonDim,
    onErrorContainer = CrimsonWarning,
    background = PitchBlack,
    onBackground = TextPrimary,
    surface = DarkSlate,
    onSurface = TextPrimary,
    surfaceVariant = DarkSlateElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder
)

@Composable
fun FocusShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledColorScheme,
        typography = FocusShieldTypography,
        content = content
    )
}
