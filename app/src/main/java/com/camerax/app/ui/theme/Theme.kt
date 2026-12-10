package com.camerax.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

object CameraXPalette {
    val Chrome = Color(0xFF08090B)
    val Panel = Color(0xFF101216)
    val Accent = Color(0xFFF2C14E)
    val Recording = Color(0xFFE5484D)
    val TextPrimary = Color.White.copy(alpha = 0.92f)
    val TextSecondary = Color.White.copy(alpha = 0.6f)
    val TextTertiary = Color.White.copy(alpha = 0.35f)
    val Hairline = Color.White.copy(alpha = 0.14f)
    val Scrim = Color.Black.copy(alpha = 0.62f)
    val Pill = Color.White.copy(alpha = 0.16f)
}

private val CameraColorScheme = darkColorScheme(
    primary = CameraXPalette.Accent,
    onPrimary = Color(0xFF14150F),
    secondary = CameraXPalette.Accent,
    onSecondary = Color(0xFF14150F),
    tertiary = CameraXPalette.Accent,
    background = CameraXPalette.Chrome,
    onBackground = CameraXPalette.TextPrimary,
    surface = CameraXPalette.Panel,
    onSurface = CameraXPalette.TextPrimary,
    surfaceVariant = CameraXPalette.Panel,
    onSurfaceVariant = CameraXPalette.TextSecondary,
    outline = CameraXPalette.Hairline,
    error = CameraXPalette.Recording,
    onError = Color.White
)

private val Sans = FontFamily.SansSerif

private val CameraTypography = Typography(
    displayLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium)
)

@Composable
fun CameraXTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
    MaterialTheme(
        colorScheme = CameraColorScheme,
        typography = CameraTypography,
        content = content
    )
}
