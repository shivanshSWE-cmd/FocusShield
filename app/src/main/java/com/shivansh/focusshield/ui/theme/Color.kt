package com.shivansh.focusshield.ui.theme

import androidx.compose.ui.graphics.Color

val DeepCharcoal = Color(0xFF121417)
val WarmSlate = Color(0xFF1B1F24)
val WarmSlateElevated = Color(0xFF22272E)
val SubtleBorder = Color(0xFF2A3038)

val SoftSageGreen = Color(0xFF6BCB77)
val SoftSageDim = Color(0xFF1E3624)

val MutedSkyBlue = Color(0xFF64B5F6)
val MutedSkyDim = Color(0xFF1D3144)

val WarmCoral = Color(0xFFE57373)
val WarmCoralDim = Color(0xFF3E2225)

val TextPrimary = Color(0xFFE6E8EB)
val TextSecondary = Color(0xFF9AA0A6)
val TextMuted = Color(0xFF6E747B)

fun categoryColor(category: String): Color = when (category.lowercase()) {
    "coding" -> MutedSkyBlue
    "reminder" -> WarmCoral
    else -> SoftSageGreen
}
