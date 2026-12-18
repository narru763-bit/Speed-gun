package com.tennisspeed.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgBlack = Color(0xFF0A0A0C)
val SurfaceCard = Color(0xFF17171B)
val SurfaceElevated = Color(0xFF222228)
val BorderSubtle = Color(0xFF2E2E36)
val TennisYellow = Color(0xFFFFE01B)
val CalibrationGreen = Color(0xFF34D399)
val BallRed = Color(0xFFEF4444)
val RecordBg = Color(0xFF3A1A1A)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF9CA3AF)
val ProMaleBlue = Color(0xFF3B82F6)
val ProFemalePink = Color(0xFFEC4899)

private val DarkScheme = darkColorScheme(
    primary = TennisYellow,
    onPrimary = Color.Black,
    secondary = CalibrationGreen,
    onSecondary = Color.Black,
    background = BgBlack,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = BallRed,
    onError = Color.White
)

@Composable
fun TennisSpeedProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
