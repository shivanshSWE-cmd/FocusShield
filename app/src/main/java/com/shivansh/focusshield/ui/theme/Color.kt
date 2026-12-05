package com.shivansh.focusshield.ui.theme

import androidx.compose.ui.graphics.Color

val PitchBlack = Color(0xFF000000)
val DarkSlate = Color(0xFF0D1117)
val DarkSlateElevated = Color(0xFF161B22)
val SlateBorder = Color(0xFF1F2937)

val NeonGreen = Color(0xFF00E676)
val NeonGreenDim = Color(0xFF004D28)

val ElectricCyan = Color(0xFF00B0FF)
val ElectricCyanDim = Color(0xFF003B57)

val CrimsonWarning = Color(0xFFFF1744)
val CrimsonDim = Color(0xFF4A0816)

val AmberAlert = Color(0xFFFFAB00)
val AmberDim = Color(0xFF4A3200)

val TextPrimary = Color(0xFFF0F6FC)
val TextSecondary = Color(0xFF8B949E)
val TextMuted = Color(0xFF6E7681)

fun subjectColor(tag: String): Color = when (tag.uppercase()) {
    "DAA" -> NeonGreen
    "DBMS" -> ElectricCyan
    "DA", "DATA ANALYTICS" -> AmberAlert
    "COI", "CONSTITUTION" -> Color(0xFFE040FB)
    "CODING" -> Color(0xFF00E5FF)
    else -> ElectricCyan
}
