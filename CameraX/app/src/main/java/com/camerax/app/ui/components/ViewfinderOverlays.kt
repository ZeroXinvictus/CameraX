package com.camerax.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.model.FocusReticleState
import com.camerax.app.model.GridMode
import com.camerax.app.ui.theme.CameraPalette
import kotlin.math.roundToInt

@Composable
fun CompositionGridOverlay(mode: GridMode, modifier: Modifier = Modifier) {
    if (mode == GridMode.OFF) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val gridColor = Color.White.copy(alpha = 0.24f)
        val stroke = 1.dp.toPx()
        when (mode) {
            GridMode.RULE_OF_THIRDS -> {
                val x1 = size.width / 3f
                val x2 = size.width * 2f / 3f
                val y1 = size.height / 3f
                val y2 = size.height * 2f / 3f
                drawLine(gridColor, Offset(x1, 0f), Offset(x1, size.height), stroke)
                drawLine(gridColor, Offset(x2, 0f), Offset(x2, size.height), stroke)
                drawLine(gridColor, Offset(0f, y1), Offset(size.width, y1), stroke)
                drawLine(gridColor, Offset(0f, y2), Offset(size.width, y2), stroke)
            }
            GridMode.GOLDEN_RATIO -> {
                val x1 = size.width * 0.382f
                val x2 = size.width * 0.618f
                val y1 = size.height * 0.382f
                val y2 = size.height * 0.618f
                drawLine(gridColor, Offset(x1, 0f), Offset(x1, size.height), stroke)
                drawLine(gridColor, Offset(x2, 0f), Offset(x2, size.height), stroke)
                drawLine(gridColor, Offset(0f, y1), Offset(size.width, y1), stroke)
                drawLine(gridColor, Offset(0f, y2), Offset(size.width, y2), stroke)
            }
            GridMode.CROSSHAIR -> {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val arm = 22.dp.toPx()
                drawLine(gridColor, Offset(cx - arm, cy), Offset(cx + arm, cy), stroke * 1.3f)
                drawLine(gridColor, Offset(cx, cy - arm), Offset(cx, cy + arm), stroke * 1.3f)
            }
            GridMode.OFF -> {
            }
        }
    }
}

@Composable
fun HorizonLevelerOverlay(tiltDegrees: Float, isLevel: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 136.dp, height = 24.dp)) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val refColor = Color.White.copy(alpha = 0.35f)
        val activeColor = if (isLevel) CameraPalette.LevelGreen else CameraPalette.OpticalAmber
        val sw = 1.5.dp.toPx()

        drawLine(refColor, Offset(0f, cy), Offset(cx - 32.dp.toPx(), cy), sw, StrokeCap.Round)
        drawLine(refColor, Offset(cx + 32.dp.toPx(), cy), Offset(size.width, cy), sw, StrokeCap.Round)

        rotate(degrees = -tiltDegrees.coerceIn(-35f, 35f), pivot = Offset(cx, cy)) {
            drawLine(
                color = activeColor,
                start = Offset(cx - 26.dp.toPx(), cy),
                end = Offset(cx + 26.dp.toPx(), cy),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = activeColor, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

@Composable
fun FocusReticleOverlay(reticle: FocusReticleState?) {
    if (reticle == null) return
    val halfPx = with(LocalDensity.current) { 36.dp.toPx() }
    val color = if (reticle.isLocked) CameraPalette.OpticalAmber else CameraPalette.InkPrimary
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (reticle.position.x - halfPx).roundToInt(),
                    (reticle.position.y - halfPx).roundToInt()
                )
            }
            .size(72.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension
            val corner = s * 0.22f
            val sw = 1.6.dp.toPx()
            drawLine(color, Offset(0f, 0f), Offset(corner, 0f), sw)
            drawLine(color, Offset(0f, 0f), Offset(0f, corner), sw)
            drawLine(color, Offset(s, 0f), Offset(s - corner, 0f), sw)
            drawLine(color, Offset(s, 0f), Offset(s, corner), sw)
            drawLine(color, Offset(0f, s), Offset(corner, s), sw)
            drawLine(color, Offset(0f, s), Offset(0f, s - corner), sw)
            drawLine(color, Offset(s, s), Offset(s - corner, s), sw)
            drawLine(color, Offset(s, s), Offset(s, s - corner), sw)
            drawCircle(color = color, radius = 2.dp.toPx(), center = Offset(s / 2f, s / 2f))
        }
        if (reticle.isLocked) {
            Text(
                text = "AE/AF LOCK",
                color = CameraPalette.OpticalAmber,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 16.dp)
                    .background(CameraPalette.Scrim, RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
fun LuminanceHistogramWidget(bins: FloatArray, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(108.dp)
            .background(Color(0xA6000000), RoundedCornerShape(6.dp))
            .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(6.dp))
            .padding(6.dp)
    ) {
        Text(
            text = "LUMA",
            color = CameraPalette.InkSecondary,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Canvas(
            modifier = Modifier
                .width(96.dp)
                .height(32.dp)
        ) {
            if (bins.isEmpty()) return@Canvas
            val step = size.width / (bins.size - 1).coerceAtLeast(1)
            val fillPath = Path().apply {
                moveTo(0f, size.height)
                bins.forEachIndexed { idx, value ->
                    val x = idx * step
                    val y = size.height * (1f - value.coerceIn(0f, 1f))
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(fillPath, color = CameraPalette.InkPrimary.copy(alpha = 0.28f))
            drawPath(fillPath, color = CameraPalette.InkPrimary.copy(alpha = 0.85f), style = Stroke(width = 1.dp.toPx()))
        }
    }
}

@Composable
fun FocusPeakingIndicator(score: Float, modifier: Modifier = Modifier) {
    val pct = (score * 100f).roundToInt().coerceIn(0, 100)
    val accent = when {
        pct >= 55 -> CameraPalette.LevelGreen
        pct >= 28 -> CameraPalette.OpticalAmber
        else -> CameraPalette.InkSecondary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(Color(0xA6000000), RoundedCornerShape(6.dp))
            .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = "PEAK",
            color = CameraPalette.InkSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$pct%",
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
