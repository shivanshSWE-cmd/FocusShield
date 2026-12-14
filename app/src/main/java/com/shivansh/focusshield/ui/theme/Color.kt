package com.shivansh.focusshield.ui.theme

import androidx.compose.ui.graphics.Color

// Eye-Comfort Matte Obsidian & Warm Slate System (Zero Harsh Red / Zero Glare)
val MatteObsidian = Color(0xFF111315)
val WarmSlateSurface = Color(0xFF191C20)
val WarmSlateElevated = Color(0xFF21252B)
val SubtleBorder = Color(0xFF262A30)

// Calm Low-Arousal Focus & Earth Accents
val CalmSageGreen = Color(0xFF7FB069)
val CalmSageDim = Color(0xFF1E2D1A)

val WarmSandAmber = Color(0xFFD4A373)
val WarmSandDim = Color(0xFF31261B)

val MutedSteelBlue = Color(0xFF7FA1B8)
val MutedSteelDim = Color(0xFF1B2730)

// Warm Alabaster Text Hierarchy (Prevents OLED Halation)
val AlabasterText = Color(0xFFECE8E1)
val MutedCoolGray = Color(0xFF949BA4)
val SubtleMutedText = Color(0xFF6A717A)

// Compatibility aliases so existing components migrate smoothly without harsh red
val DeepCharcoal = MatteObsidian
val WarmSlate = WarmSlateSurface
val SoftSageGreen = CalmSageGreen
val SoftSageDim = CalmSageDim
val MutedSkyBlue = MutedSteelBlue
val MutedSkyDim = MutedSteelDim
val WarmCoral = WarmSandAmber
val WarmCoralDim = WarmSandDim
val TextPrimary = AlabasterText
val TextSecondary = MutedCoolGray
val TextMuted = SubtleMutedText

fun categoryColor(category: String): Color = when (category.lowercase()) {
    "coding" -> MutedSteelBlue
    "reminder" -> WarmSandAmber
    else -> CalmSageGreen
}
