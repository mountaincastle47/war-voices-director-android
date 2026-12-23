package com.warvoices.director.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF100F0E)
val CardDark = Color(0xFF1A1714)
val CardElevated = Color(0xFF221E1A)
val BorderDark = Color(0xFF3F362C)
val BrassGold = Color(0xFFE8BA62)
val BrassDim = Color(0xFF7A5822)
val NarratorGold = Color(0xFFF5CE7A)
val TranslationCream = Color(0xFFE4C482)
val TextPrimary = Color(0xFFEEE8DC)
val TextMuted = Color(0xFFA89E8E)
val DangerRed = Color(0xFFC83E30)
val OkGreen = Color(0xFF4F8A5B)

private val WarVoicesColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = Color(0xFF1A140C),
    secondary = BrassDim,
    onSecondary = Color.White,
    background = BgDark,
    onBackground = TextPrimary,
    surface = CardDark,
    onSurface = TextPrimary,
    surfaceVariant = CardElevated,
    onSurfaceVariant = TextMuted,
    error = DangerRed,
)

@Composable
fun WarVoicesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WarVoicesColorScheme,
        content = content,
    )
}
