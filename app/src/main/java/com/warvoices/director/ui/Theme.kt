package com.warvoices.director.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.warvoices.director.engine.Front

object TacColors {
    val Bg = Color(0xFF0D1115)
    val CardBg = Color(0xFF12181E)
    val CardBorder = Color(0xFF283440)
    val LogBg = Color(0xFF0E1318)
    val InputBg = Color(0xFF0C1016)
    val AccentGreen = Color(0xFF6AE298)
    val AccentHeader = Color(0xFF78C8A0)
    val ActiveFill = Color(0xFF1E6042)
    val BedOnFill = Color(0xFF248452)
    val BedOffFill = Color(0xFF4C2A2A)
    val NeutralBtn = Color(0xFF1E2832)
    val MutedText = Color(0xFF8CA0B2)
    val DimText = Color(0xFF6E8294)
    val Gold = Color(0xFFF0D476)
    val Amber = Color(0xFFECC458)
    val Red = Color(0xFFE8524A)
    val RedSoft = Color(0xFFF56E64)
    val CyanSoft = Color(0xFFB0D6EC)
    val MeterBg = Color(0xFF0A0E12)
    val MeterGreen = Color(0xFF42D480)
    val MeterYellow = Color(0xFFECBE3E)
    val MeterRed = Color(0xFFEB4C3E)
}

fun frontBadgeColor(front: Front): Color = when (front) {
    Front.WESTERN -> Color(0xFF286E5A)
    Front.ITALIAN -> Color(0xFF386044)
    Front.EASTERN -> Color(0xFF4C526C)
    Front.MIDDLE_EAST -> Color(0xFF8C6E20)
    Front.AIR_ASSAULT -> Color(0xFF3E607E)
    Front.OTHER -> Color(0xFF4A4A4A)
}

private val WarVoicesDarkScheme = darkColorScheme(
    primary = TacColors.AccentGreen,
    onPrimary = Color(0xFF08140D),
    secondary = TacColors.AccentHeader,
    background = TacColors.Bg,
    onBackground = Color(0xFFE6EEF4),
    surface = TacColors.CardBg,
    onSurface = Color(0xFFE6EEF4),
    surfaceVariant = Color(0xFF1C242D),
    onSurfaceVariant = TacColors.MutedText,
    outline = TacColors.CardBorder,
    error = TacColors.Red,
)

@Composable
fun WarVoicesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WarVoicesDarkScheme,
        content = content,
    )
}
