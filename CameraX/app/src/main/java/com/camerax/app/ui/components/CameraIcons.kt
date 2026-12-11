package com.camerax.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.camerax.app.model.FlashMode
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FlashIcon(mode: FlashMode, tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.10f)
            lineTo(w * 0.24f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.90f)
            lineTo(w * 0.76f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.44f)
            close()
        }
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (mode == FlashMode.ON || mode == FlashMode.TORCH) {
            drawPath(bolt, color = tint)
        } else {
            drawPath(bolt, color = tint, style = stroke)
        }
        if (mode == FlashMode.OFF) {
            drawLine(
                color = tint,
                start = Offset(w * 0.14f, h * 0.14f),
                end = Offset(w * 0.86f, h * 0.86f),
                strokeWidth = w * 0.09f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun LivePhotoIcon(enabled: Boolean, tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val rOuter = this.size.minDimension * 0.42f
        val rMid = this.size.minDimension * 0.27f
        val rInner = this.size.minDimension * 0.12f
        val strokeWidth = this.size.minDimension * 0.075f

        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0)
            val dotX = center.x + (rOuter * cos(angle)).toFloat()
            val dotY = center.y + (rOuter * sin(angle)).toFloat()
            drawCircle(color = tint, radius = strokeWidth * 0.55f, center = Offset(dotX, dotY))
        }
        drawCircle(color = tint, radius = rMid, center = center, style = Stroke(width = strokeWidth))
        drawCircle(color = tint, radius = rInner, center = center)
        if (!enabled) {
            drawLine(
                color = tint,
                start = Offset(this.size.width * 0.16f, this.size.height * 0.16f),
                end = Offset(this.size.width * 0.84f, this.size.height * 0.84f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun StabilizationIcon(enabled: Boolean, tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.28f, h * 0.24f),
            size = Size(w * 0.44f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
            style = Stroke(width = sw)
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.14f, h * 0.34f),
            end = Offset(w * 0.14f, h * 0.66f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.86f, h * 0.34f),
            end = Offset(w * 0.86f, h * 0.66f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        if (!enabled) {
            drawLine(
                color = tint,
                start = Offset(w * 0.14f, h * 0.14f),
                end = Offset(w * 0.86f, h * 0.86f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun FilterRingsIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.23f
        val stroke = Stroke(width = w * 0.085f)
        drawCircle(color = tint, radius = r, center = Offset(w * 0.50f, h * 0.35f), style = stroke)
        drawCircle(color = tint, radius = r, center = Offset(w * 0.35f, h * 0.63f), style = stroke)
        drawCircle(color = tint, radius = r, center = Offset(w * 0.65f, h * 0.63f), style = stroke)
    }
}

@Composable
fun FlipCameraIcon(tint: Color, size: Dp = 24.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        val topArc = Path().apply {
            moveTo(w * 0.20f, h * 0.44f)
            cubicTo(w * 0.24f, h * 0.18f, w * 0.72f, h * 0.16f, w * 0.80f, h * 0.40f)
        }
        val bottomArc = Path().apply {
            moveTo(w * 0.80f, h * 0.56f)
            cubicTo(w * 0.76f, h * 0.82f, w * 0.28f, h * 0.84f, w * 0.20f, h * 0.60f)
        }
        drawPath(topArc, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawPath(bottomArc, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round))

        drawLine(tint, Offset(w * 0.80f, h * 0.40f), Offset(w * 0.66f, h * 0.36f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.80f, h * 0.40f), Offset(w * 0.82f, h * 0.26f), sw, StrokeCap.Round)

        drawLine(tint, Offset(w * 0.20f, h * 0.60f), Offset(w * 0.34f, h * 0.64f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.20f, h * 0.60f), Offset(w * 0.18f, h * 0.74f), sw, StrokeCap.Round)
    }
}

@Composable
fun SettingsGearIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val rInner = this.size.minDimension * 0.17f
        val rMid = this.size.minDimension * 0.31f
        val rOuter = this.size.minDimension * 0.43f
        val sw = this.size.minDimension * 0.085f

        drawCircle(tint, radius = rInner, center = center, style = Stroke(width = sw))
        drawCircle(tint, radius = rMid, center = center, style = Stroke(width = sw * 0.75f))
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val start = Offset(
                center.x + (rMid * cos(angle)).toFloat(),
                center.y + (rMid * sin(angle)).toFloat()
            )
            val end = Offset(
                center.x + (rOuter * cos(angle)).toFloat(),
                center.y + (rOuter * sin(angle)).toFloat()
            )
            drawLine(tint, start, end, strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun CloseIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val p = this.size.minDimension * 0.22f
        val sw = this.size.minDimension * 0.095f
        drawLine(tint, Offset(p, p), Offset(this.size.width - p, this.size.height - p), sw, StrokeCap.Round)
        drawLine(tint, Offset(this.size.width - p, p), Offset(p, this.size.height - p), sw, StrokeCap.Round)
    }
}

@Composable
fun BackArrowIcon(tint: Color, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.09f
        drawLine(tint, Offset(w * 0.78f, h * 0.50f), Offset(w * 0.24f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.46f, h * 0.24f), Offset(w * 0.22f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.46f, h * 0.76f), Offset(w * 0.22f, h * 0.50f), sw, StrokeCap.Round)
    }
}

@Composable
fun TrashIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawLine(tint, Offset(w * 0.20f, h * 0.26f), Offset(w * 0.80f, h * 0.26f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), sw, StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.27f, h * 0.26f),
            size = Size(w * 0.46f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = sw)
        )
        drawLine(tint, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.70f), sw * 0.8f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.70f), sw * 0.8f, StrokeCap.Round)
    }
}

@Composable
fun ShareIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        val r = w * 0.11f
        val left = Offset(w * 0.24f, h * 0.50f)
        val topRight = Offset(w * 0.74f, h * 0.24f)
        val bottomRight = Offset(w * 0.74f, h * 0.76f)
        drawLine(tint, left, topRight, sw)
        drawLine(tint, left, bottomRight, sw)
        drawCircle(tint, r, left)
        drawCircle(tint, r, topRight)
        drawCircle(tint, r, bottomRight)
    }
}

@Composable
fun PlayTriangleIcon(tint: Color, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.82f)
            close()
        }
        drawPath(path, color = tint)
    }
}

@Composable
fun PauseBarsIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(tint, Offset(w * 0.22f, h * 0.18f), Size(w * 0.20f, h * 0.64f), CornerRadius(3f, 3f))
        drawRoundRect(tint, Offset(w * 0.58f, h * 0.18f), Size(w * 0.20f, h * 0.64f), CornerRadius(3f, 3f))
    }
}
