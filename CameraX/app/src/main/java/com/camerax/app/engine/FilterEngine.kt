package com.camerax.app.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.camerax.app.model.AspectRatioMode
import com.camerax.app.model.FilterPreset
import kotlin.math.max
import kotlin.math.min

object FilterEngine {

    fun processCapturedBitmap(
        source: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean,
        aspectRatioMode: AspectRatioMode,
        filterPreset: FilterPreset,
        applyClarity: Boolean
    ): Bitmap {
        val oriented = orientBitmap(source, rotationDegrees, mirrorHorizontal)
        val cropped = cropToAspect(oriented, aspectRatioMode)
        if (cropped !== oriented && oriented !== source) {
            oriented.recycle()
        }

        val filtered = applyColorPreset(cropped, filterPreset)
        if (filtered !== cropped && cropped !== source) {
            cropped.recycle()
        }

        val finalBitmap = if (applyClarity && filterPreset.sharpnessBoost > 0.05f) {
            val sharp = applyAdaptiveUnsharpMask(filtered, filterPreset.sharpnessBoost)
            if (sharp !== filtered && filtered !== source) {
                filtered.recycle()
            }
            sharp
        } else {
            filtered
        }
        return finalBitmap
    }

    private fun orientBitmap(source: Bitmap, rotationDegrees: Int, mirrorHorizontal: Boolean): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontal) return source
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            if (mirrorHorizontal) {
                postScale(-1f, 1f)
            }
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun cropToAspect(source: Bitmap, mode: AspectRatioMode): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val targetRatio = if (srcW > srcH) 1f / mode.ratio else mode.ratio
        val currentRatio = srcW.toFloat() / srcH.toFloat()
        if (kotlin.math.abs(currentRatio - targetRatio) < 0.02f) return source

        val cropW: Int
        val cropH: Int
        if (currentRatio > targetRatio) {
            cropH = srcH
            cropW = (srcH * targetRatio).toInt().coerceIn(1, srcW)
        } else {
            cropW = srcW
            cropH = (srcW / targetRatio).toInt().coerceIn(1, srcH)
        }
        val left = (srcW - cropW) / 2
        val top = (srcH - cropH) / 2
        return Bitmap.createBitmap(source, left, top, cropW, cropH)
    }

    private fun applyColorPreset(source: Bitmap, preset: FilterPreset): Bitmap {
        if (preset == FilterPreset.NATURAL && preset.vignetteStrength <= 0f) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(preset.matrix))
        canvas.drawBitmap(source, 0f, 0f, paint)

        if (preset.vignetteStrength > 0.01f) {
            val radius = max(source.width, source.height) * 0.72f
            val alpha = (preset.vignetteStrength * 185f).toInt().coerceIn(0, 185)
            val edgeColor = (alpha shl 24)
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            vignettePaint.shader = RadialGradient(
                source.width / 2f,
                source.height / 2f,
                radius,
                intArrayOf(0x00000000, 0x00000000, edgeColor),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, source.width.toFloat(), source.height.toFloat(), vignettePaint)
        }
        return result
    }

    fun applyAdaptiveUnsharpMask(source: Bitmap, amount: Float): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 4 || h < 4 || w * h > 16_000_000) return source
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = pixels.copyOf()
        val strength = amount.coerceIn(0.1f, 0.6f)

        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = (y - 1) * w
            val rowDown = (y + 1) * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = pixels[idx]
                val u = pixels[rowUp + x]
                val d = pixels[rowDown + x]
                val l = pixels[idx - 1]
                val r = pixels[idx + 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((u shr 16) and 0xFF) + ((d shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) shr 2
                val avgG = (((u shr 8) and 0xFF) + ((d shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) shr 2
                val avgB = ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) shr 2

                val diffR = cr - avgR
                val diffG = cg - avgG
                val diffB = cb - avgB

                if (kotlin.math.abs(diffR) + kotlin.math.abs(diffG) + kotlin.math.abs(diffB) > 12) {
                    val nr = min(255, max(0, (cr + diffR * strength).toInt()))
                    val ng = min(255, max(0, (cg + diffG * strength).toInt()))
                    val nb = min(255, max(0, (cb + diffB * strength).toInt()))
                    out[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
        val sharpened = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        sharpened.setPixels(out, 0, w, 0, 0, w, h)
        return sharpened
    }
}
