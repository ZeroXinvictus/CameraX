package com.camerax.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.camerax.app.ui.theme.CameraXPalette

data class FocusIndicator(
    val x: Float,
    val y: Float,
    val stamp: Long = 0L
)

@Composable
fun CameraChrome(
    gridEnabled: Boolean,
    modifier: Modifier = Modifier,
    focusIndicator: FocusIndicator? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize().background(CameraXPalette.Chrome)) {
        content()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to CameraXPalette.Chrome.copy(alpha = 0.55f),
                        0.18f to Color.Transparent,
                        0.78f to Color.Transparent,
                        1f to CameraXPalette.Chrome.copy(alpha = 0.78f)
                    )
                )
        )
        if (gridEnabled) {
            GridOverlay(modifier = Modifier.fillMaxSize())
        }
        focusIndicator?.let { indicator ->
            FocusReticle(indicator = indicator, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun GridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val line = Color.White.copy(alpha = 0.18f)
        val thickness = 1f
        val thirdX = size.width / 3f
        val thirdY = size.height / 3f
        listOf(thirdX, thirdX * 2f).forEach { x ->
            drawRect(
                color = line,
                topLeft = Offset(x - thickness / 2f, 0f),
                size = Size(thickness, size.height)
            )
        }
        listOf(thirdY, thirdY * 2f).forEach { y ->
            drawRect(
                color = line,
                topLeft = Offset(0f, y - thickness / 2f),
                size = Size(size.width, thickness)
            )
        }
    }
}

@Composable
private fun FocusReticle(
    indicator: FocusIndicator,
    modifier: Modifier = Modifier
) {
    val scale = remember { Animatable(1f) }
    val ringScale = remember { Animatable(0f) }
    val ringAlpha = remember { Animatable(0f) }

    LaunchedEffect(indicator.stamp, indicator.x, indicator.y) {
        scale.snapTo(1f)
        ringScale.snapTo(0f)
        ringAlpha.snapTo(0.9f)
        scale.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        ringScale.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
        ringAlpha.animateTo(0f, tween(durationMillis = 320))
    }

    Canvas(modifier = modifier) {
        val center = Offset(indicator.x, indicator.y)
        val base = 28.dp.toPx()
        val boxSize = base * 2f * scale.value.coerceAtLeast(0.01f)
        val stroke = 1.6.dp.toPx()
        val left = center.x - boxSize / 2f
        val top = center.y - boxSize / 2f
        drawRect(
            color = Color.White.copy(alpha = 0.95f),
            topLeft = Offset(left, top),
            size = Size(boxSize, boxSize),
            style = Stroke(width = stroke)
        )
        if (ringAlpha.value > 0.01f) {
            val radius = base * (1.1f + 1.5f * ringScale.value)
            drawCircle(
                color = Color.White.copy(alpha = ringAlpha.value),
                radius = radius,
                center = center,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}
