package com.camerax.app.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class CameraFilter(
    val id: String,
    val label: String,
    val tagline: String,
    val swatchTop: Int,
    val swatchBottom: Int
)

object FilterEngine {

    val FILTERS: List<CameraFilter> = listOf(
        CameraFilter(
            id = "original",
            label = "Original",
            tagline = "Neutral capture",
            swatchTop = 0xFF3A3F47.toInt(),
            swatchBottom = 0xFF8B929C.toInt(),
        ),
        CameraFilter(
            id = "vivid",
            label = "Vivid",
            tagline = "Punchy contrast and saturation",
            swatchTop = 0xFFFF7A45.toInt(),
            swatchBottom = 0xFFFFD23F.toInt(),
        ),
        CameraFilter(
            id = "cinematic",
            label = "Cinematic",
            tagline = "Teal shadows, warm highlights",
            swatchTop = 0xFF0E4C5C.toInt(),
            swatchBottom = 0xFFE0A45E.toInt(),
        ),
        CameraFilter(
            id = "noir",
            label = "Noir",
            tagline = "True monochrome contrast",
            swatchTop = 0xFF111111.toInt(),
            swatchBottom = 0xFFE8E8E8.toInt(),
        ),
        CameraFilter(
            id = "sepia",
            label = "Sepia",
            tagline = "Warm vintage tone",
            swatchTop = 0xFF6B4423.toInt(),
            swatchBottom = 0xFFD9B382.toInt(),
        ),
        CameraFilter(
            id = "arctic",
            label = "Arctic",
            tagline = "Cool blue daylight",
            swatchTop = 0xFF0A2540.toInt(),
            swatchBottom = 0xFF7FC8F8.toInt(),
        ),
        CameraFilter(
            id = "sunset",
            label = "Sunset",
            tagline = "Golden hour warmth",
            swatchTop = 0xFF7A1F3D.toInt(),
            swatchBottom = 0xFFFFC15E.toInt(),
        ),
        CameraFilter(
            id = "emerald",
            label = "Emerald",
            tagline = "Deep green foliage",
            swatchTop = 0xFF053B2C.toInt(),
            swatchBottom = 0xFF7BD389.toInt(),
        ),
        CameraFilter(
            id = "golden",
            label = "Golden",
            tagline = "Lifted amber highlights",
            swatchTop = 0xFF3A2A0C.toInt(),
            swatchBottom = 0xFFF6C445.toInt(),
        ),
        CameraFilter(
            id = "mono_blue",
            label = "Blue Steel",
            tagline = "Cold cyan monochrome",
            swatchTop = 0xFF0B1B2B.toInt(),
            swatchBottom = 0xFF9FC6DE.toInt(),
        ),
        CameraFilter(
            id = "film",
            label = "Film",
            tagline = "Faded analogue stock",
            swatchTop = 0xFF2B2A26.toInt(),
            swatchBottom = 0xFFB9A98C.toInt(),
        ),
        CameraFilter(
            id = "fade",
            label = "Fade",
            tagline = "Lifted blacks, soft contrast",
            swatchTop = 0xFF3A3A42.toInt(),
            swatchBottom = 0xFFB0AFA8.toInt(),
        ),
    )

    private val gradientFilters = setOf("cinematic", "sunset", "film", "fade", "golden")

    fun filterById(id: String): CameraFilter {
        return FILTERS.firstOrNull { it.id == id } ?: FILTERS.first()
    }

    fun colorMatrixValues(filterId: String): FloatArray {
        return when (filterId) {
            "vivid" -> floatArrayOf(
                1.32f, 0.00f, 0.00f, 0f, 0f,
                0.00f, 1.26f, 0.00f, 0f, 0f,
                0.00f, 0.00f, 1.18f, 0f, 0f,
                -0.04f, -0.03f, -0.02f, 1f, 0f,
            )
            "cinematic" -> floatArrayOf(
                1.04f, 0.02f, 0.02f, 0f, -4f,
                0.01f, 1.00f, 0.01f, 0f, -1f,
                0.02f, 0.04f, 1.08f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f,
            )
            "noir" -> floatArrayOf(
                0.34f, 0.60f, 0.06f, 0f, 0f,
                0.34f, 0.60f, 0.06f, 0f, 0f,
                0.34f, 0.60f, 0.06f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
            "sepia" -> floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
            "arctic" -> floatArrayOf(
                0.88f, 0.02f, 0.02f, 0f, -4f,
                0.00f, 0.98f, 0.06f, 0f, 2f,
                0.04f, 0.10f, 1.20f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f,
            )
            "sunset" -> floatArrayOf(
                1.16f, 0.06f, 0.00f, 0f, 8f,
                0.02f, 1.02f, 0.02f, 0f, 2f,
                0.00f, 0.00f, 0.86f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f,
            )
            "emerald" -> floatArrayOf(
                0.84f, 0.06f, 0.00f, 0f, -6f,
                0.04f, 1.16f, 0.02f, 0f, 4f,
                0.00f, 0.14f, 0.86f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f,
            )
            "golden" -> floatArrayOf(
                1.18f, 0.08f, 0.00f, 0f, 6f,
                0.02f, 1.04f, 0.00f, 0f, 2f,
                0.00f, 0.02f, 0.80f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f,
            )
            "mono_blue" -> floatArrayOf(
                0.28f, 0.52f, 0.10f, 0f, -6f,
                0.30f, 0.56f, 0.08f, 0f, 0f,
                0.42f, 0.70f, 0.12f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f,
            )
            "film" -> floatArrayOf(
                1.06f, 0.04f, 0.02f, 0f, 6f,
                0.02f, 1.00f, 0.02f, 0f, 2f,
                0.02f, 0.02f, 0.94f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f,
            )
            "fade" -> floatArrayOf(
                0.94f, 0.03f, 0.03f, 0f, 10f,
                0.03f, 0.92f, 0.03f, 0f, 10f,
                0.03f, 0.03f, 0.90f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f,
            )
            else -> floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }
    }

    fun apply(bitmap: Bitmap, filterId: String): Bitmap {
        if (filterId == "original") return bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val matrix = ColorMatrix(colorMatrixValues(filterId))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        if (filterId in gradientFilters) {
            applyGradientPass(canvas, filterId, bitmap.width, bitmap.height)
        }
        return output
    }

    private fun applyGradientPass(canvas: Canvas, filterId: String, width: Int, height: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val (topColor, bottomColor, mode) = when (filterId) {
            "cinematic" -> Triple(0x2200D8C8.toInt(), 0x33FFB05A.toInt(), PorterDuff.Mode.SCREEN)
            "sunset" -> Triple(0x28FF9A3C.toInt(), 0x2EFF4D6D.toInt(), PorterDuff.Mode.SCREEN)
            "film" -> Triple(0x1AE8DCC0.toInt(), 0x1A2E3B4A.toInt(), PorterDuff.Mode.MULTIPLY)
            "fade" -> Triple(0x1AFFFFFF.toInt(), 0x22FFE9C9.toInt(), PorterDuff.Mode.SCREEN)
            else -> Triple(0x22FFD27A.toInt(), 0x22000000.toInt(), PorterDuff.Mode.SCREEN)
        }
        val shader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            topColor,
            bottomColor,
            Shader.TileMode.CLAMP,
        )
        paint.shader = shader
        paint.xfermode = PorterDuffXfermode(mode)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    fun applyToJpeg(jpeg: ByteArray, filterId: String, quality: Int = 95): ByteArray {
        if (filterId == "original") return jpeg
        val source = android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
            ?: return jpeg
        return try {
            val filtered = apply(source, filterId)
            val stream = java.io.ByteArrayOutputStream()
            filtered.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            if (filtered !== source) filtered.recycle()
            source.recycle()
            stream.toByteArray()
        } catch (error: Throwable) {
            source.recycle()
            jpeg
        }
    }

    fun applyFovExpansion(bitmap: Bitmap, expansion: Float): Bitmap {
        if (expansion <= 1.001f) return bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val maxWidth = 1600
        val scale = if (bitmap.width > maxWidth) maxWidth.toFloat() / bitmap.width else 1f
        val workWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val workHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val working = Bitmap.createScaledBitmap(bitmap, workWidth, workHeight, true)
        val output = Bitmap.createBitmap(workWidth, workHeight, Bitmap.Config.ARGB_8888)
        val centerX = (workWidth - 1) / 2f
        val centerY = (workHeight - 1) / 2f
        val maxRadius = kotlin.math.min(centerX, centerY)
        if (maxRadius <= 1f) {
            if (working !== bitmap) working.recycle()
            return output
        }
        val pixels = IntArray(workWidth * workHeight)
        working.getPixels(pixels, 0, workWidth, 0, 0, workWidth, workHeight)
        val outputPixels = IntArray(workWidth * workHeight)
        val exponent = 1.0 / expansion.toDouble()
        for (y in 0 until workHeight) {
            for (x in 0 until workWidth) {
                val dx = x - centerX
                val dy = y - centerY
                val radius = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (radius > maxRadius) {
                    outputPixels[y * workWidth + x] = pixels[y * workWidth + x]
                    continue
                }
                val normalized = (radius / maxRadius).coerceIn(0f, 1f)
                val sourceRadius = Math.pow(normalized.toDouble(), exponent).toFloat() * maxRadius
                val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                val sourceX = (centerX + sourceRadius * Math.cos(angle).toFloat()).toInt()
                    .coerceIn(0, workWidth - 1)
                val sourceY = (centerY + sourceRadius * Math.sin(angle).toFloat()).toInt()
                    .coerceIn(0, workHeight - 1)
                outputPixels[y * workWidth + x] = pixels[sourceY * workWidth + sourceX]
            }
        }
        output.setPixels(outputPixels, 0, workWidth, 0, 0, workWidth, workHeight)
        if (working !== bitmap) working.recycle()
        return output
    }
}
