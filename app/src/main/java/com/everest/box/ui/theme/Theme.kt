package com.everest.box.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Everest blue palette + iOS-style system accents. Change brand colours here only. */
object Everest {
    val Navy = Color(0xFF061A3A)
    val Deep = Color(0xFF0A2A5E)
    val Night = Color(0xFF020B1C)
    val Blue = Color(0xFF0F5BD8)
    val Sky = Color(0xFF3D8BFF)
    val Ice = Color(0xFFE8F1FF)

    val Success = Color(0xFF34C759)
    val Warning = Color(0xFFFF9F0A)
    val Danger = Color(0xFFFF453A)

    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.66f)
    val TextTertiary = Color.White.copy(alpha = 0.42f)
    val Glass = Color.White.copy(alpha = 0.07f)
    val GlassStroke = Color.White.copy(alpha = 0.10f)
}

private val Scheme = darkColorScheme(
    primary = Everest.Blue,
    onPrimary = Color.White,
    secondary = Everest.Sky,
    background = Everest.Navy,
    onBackground = Color.White,
    surface = Everest.Deep,
    onSurface = Color.White,
    error = Everest.Danger,
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
)

@Composable
fun EverestTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
}
