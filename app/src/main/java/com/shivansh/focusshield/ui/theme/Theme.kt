package com.shivansh.focusshield.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SanctuaryDarkColorScheme = darkColorScheme(
    primary = CalmSageGreen,
    onPrimary = Color(0xFF0F160C),
    primaryContainer = CalmSageDim,
    onPrimaryContainer = CalmSageGreen,
    secondary = WarmSandAmber,
    onSecondary = Color(0xFF1E150B),
    secondaryContainer = WarmSandDim,
    onSecondaryContainer = WarmSandAmber,
    tertiary = MutedSteelBlue,
    onTertiary = Color(0xFF0D151B),
    tertiaryContainer = MutedSteelDim,
    onTertiaryContainer = MutedSteelBlue,
    error = WarmSandAmber,
    onError = Color(0xFF1E150B),
    errorContainer = WarmSandDim,
    onErrorContainer = WarmSandAmber,
    background = MatteObsidian,
    onBackground = AlabasterText,
    surface = WarmSlateSurface,
    onSurface = AlabasterText,
    surfaceVariant = WarmSlateElevated,
    onSurfaceVariant = MutedCoolGray,
    outline = SubtleBorder
)

@Composable
fun FocusShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SanctuaryDarkColorScheme,
        typography = FocusShieldTypography,
        content = content
    )
}
