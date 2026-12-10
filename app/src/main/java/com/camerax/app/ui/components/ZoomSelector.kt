package com.camerax.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.ui.theme.CameraXPalette
import kotlin.math.abs

@Composable
fun ZoomSelector(
    zoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    options: List<Float> = listOf(0.5f, 1f, 2f)
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { option ->
            ZoomPill(
                label = formatZoom(option),
                active = abs(zoomRatio - option) < 0.06f,
                onClick = { onZoomChange(option) }
            )
        }
    }
}

@Composable
private fun ZoomPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0.72f,
        animationSpec = tween(180),
        label = "zoomPillAlpha"
    )
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 40.dp, minHeight = 32.dp)
            .clip(shape)
            .background(if (active) Color.White else CameraXPalette.Pill.copy(alpha = alpha))
            .border(
                width = 1.dp,
                color = if (active) Color.Transparent else Color.White.copy(alpha = 0.12f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color(0xFF08090B) else CameraXPalette.TextPrimary.copy(alpha = alpha),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

fun formatZoom(ratio: Float): String {
    return if (ratio % 1f == 0f) {
        ratio.toInt().toString()
    } else {
        String.format("%.1f", ratio)
    }
}
