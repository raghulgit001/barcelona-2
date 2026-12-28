package com.barcelonafc.v2.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object BarcaColors {
    val Bg = Color(0xFF090F1E)
    val Card = Color(0xFF111B30)
    val CardElevated = Color(0xFF17243F)
    val Border = Color(0x1FFFFFFF)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
    val Blue = Color(0xFF004D98)
    val BlueBright = Color(0xFF3B82F6)
    val Garnet = Color(0xFFA50044)
    val GarnetBright = Color(0xFFE11D48)
    val Gold = Color(0xFFFDE047)
    val WinGreen = Color(0xFF16A34A)
    val DrawGray = Color(0xFF64748B)
    val DrawAmber = Color(0xFFD97706)
    val LossRed = Color(0xFFDC2626)
    val PitchLight = Color(0xFF1B703D)
    val PitchDark = Color(0xFF166134)

    fun ratingColor(rating: Double?): Color = when {
        rating == null -> Color(0xFF64748B)
        rating >= 9.0 -> Color(0xFF1B8CE8)
        rating >= 8.0 -> Color(0xFF16A34A)
        rating >= 7.0 -> Color(0xFF65A30D)
        rating >= 6.0 -> Color(0xFFD97706)
        else -> Color(0xFFDC2626)
    }

    fun formColor(code: String): Color = when (code.uppercase()) {
        "W" -> WinGreen
        "D" -> DrawGray
        "L" -> LossRed
        else -> Color(0xFF475569)
    }
}

private val DarkPalette = darkColorScheme(
    primary = BarcaColors.BlueBright,
    onPrimary = Color.White,
    secondary = BarcaColors.CardElevated,
    onSecondary = BarcaColors.TextPrimary,
    background = BarcaColors.Bg,
    onBackground = BarcaColors.TextPrimary,
    surface = BarcaColors.Card,
    onSurface = BarcaColors.TextPrimary,
    surfaceVariant = BarcaColors.CardElevated,
    onSurfaceVariant = BarcaColors.TextMuted,
    outline = BarcaColors.Border
)

@Composable
fun Barcelona2Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}
