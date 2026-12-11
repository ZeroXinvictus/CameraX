package com.camerax.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object CameraPalette {
    val PitchBlack = Color(0xFF000000)
    val SurfaceDark = Color(0xFF111113)
    val SurfaceElevated = Color(0xFF1B1B1F)
    val Hairline = Color(0xFF2C2C30)
    val InkPrimary = Color(0xFFF5F5F7)
    val InkSecondary = Color(0xFF9A9AA0)
    val OpticalAmber = Color(0xFFF5A623)
    val RecordRed = Color(0xFFE53935)
    val LevelGreen = Color(0xFF30D158)
    val Scrim = Color(0x99000000)
}

private val CameraDarkColors = darkColorScheme(
    primary = CameraPalette.OpticalAmber,
    onPrimary = CameraPalette.PitchBlack,
    background = CameraPalette.PitchBlack,
    onBackground = CameraPalette.InkPrimary,
    surface = CameraPalette.SurfaceDark,
    onSurface = CameraPalette.InkPrimary,
    surfaceVariant = CameraPalette.SurfaceElevated,
    onSurfaceVariant = CameraPalette.InkSecondary,
    outline = CameraPalette.Hairline,
    error = CameraPalette.RecordRed
)

private val CameraTypography = Typography(
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.6.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.7.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    )
)

@Composable
fun CameraXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CameraDarkColors,
        typography = CameraTypography,
        content = content
    )
}
