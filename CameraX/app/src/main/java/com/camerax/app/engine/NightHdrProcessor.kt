package com.camerax.app.engine

import android.graphics.Bitmap
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object NightHdrProcessor {

    fun mergeNightFrames(frames: List<Bitmap>): Bitmap {
        if (frames.isEmpty()) {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
        if (frames.size == 1) {
            return enhanceSingleNightFrame(frames.first())
        }

        val base = frames.first()
        val width = base.width
        val height = base.height
        val count = width * height
        val sumR = IntArray(count)
        val sumG = IntArray(count)
        val sumB = IntArray(count)
        val rowBuffer = IntArray(count)
        var validFrames = 0

        for (frame in frames) {
            val aligned = if (frame.width == width && frame.height == height) {
                frame
            } else {
                Bitmap.createScaledBitmap(frame, width, height, true)
            }
            aligned.getPixels(rowBuffer, 0, width, 0, 0, width, height)
            for (i in 0 until count) {
                val p = rowBuffer[i]
                sumR[i] += (p shr 16) and 0xFF
                sumG[i] += (p shr 8) and 0xFF
                sumB[i] += p and 0xFF
            }
            validFrames++
            if (aligned !== frame) {
                aligned.recycle()
            }
        }

        val gammaLut = IntArray(256) { v ->
            val norm = v / 255.0
            val lifted = norm.pow(0.76) * 1.08
            val toneMapped = lifted / (1.0 + 0.14 * lifted)
            min(255, max(0, (toneMapped * 255.0).toInt()))
        }

        val outPixels = IntArray(count)
        val divisor = validFrames.coerceAtLeast(1)
        for (i in 0 until count) {
            val r = gammaLut[(sumR[i] / divisor).coerceIn(0, 255)]
            val g = gammaLut[(sumG[i] / divisor).coerceIn(0, 255)]
            val b = gammaLut[(sumB[i] / divisor).coerceIn(0, 255)]
            outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val merged = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        merged.setPixels(outPixels, 0, width, 0, 0, width, height)
        return merged
    }

    private fun enhanceSingleNightFrame(frame: Bitmap): Bitmap {
        val width = frame.width
        val height = frame.height
        val count = width * height
        val pixels = IntArray(count)
        frame.getPixels(pixels, 0, width, 0, 0, width, height)

        val gammaLut = IntArray(256) { v ->
            val norm = v / 255.0
            val lifted = norm.pow(0.74) * 1.12
            min(255, max(0, (lifted * 255.0).toInt()))
        }

        for (i in 0 until count) {
            val p = pixels[i]
            val r = gammaLut[(p shr 16) and 0xFF]
            val g = gammaLut[(p shr 8) and 0xFF]
            val b = gammaLut[p and 0xFF]
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    fun fuseHdrFrames(frames: List<Bitmap>): Bitmap {
        if (frames.isEmpty()) {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
        if (frames.size == 1) {
            return frames.first().copy(Bitmap.Config.ARGB_8888, true)
        }

        val base = frames.first()
        val width = base.width
        val height = base.height
        val count = width * height
        val accR = FloatArray(count)
        val accG = FloatArray(count)
        val accB = FloatArray(count)
        val accW = FloatArray(count)
        val buffer = IntArray(count)

        val weightLut = FloatArray(256) { lum ->
            val diff = (lum / 255f) - 0.5f
            exp((-diff * diff / (2f * 0.22f * 0.22f)).toDouble()).toFloat().coerceAtLeast(0.02f)
        }

        for (frame in frames) {
            val aligned = if (frame.width == width && frame.height == height) {
                frame
            } else {
                Bitmap.createScaledBitmap(frame, width, height, true)
            }
            aligned.getPixels(buffer, 0, width, 0, 0, width, height)
            for (i in 0 until count) {
                val p = buffer[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val lum = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
                val w = weightLut[lum]
                accR[i] += r * w
                accG[i] += g * w
                accB[i] += b * w
                accW[i] += w
            }
            if (aligned !== frame) {
                aligned.recycle()
            }
        }

        val outPixels = IntArray(count)
        for (i in 0 until count) {
            val w = accW[i].coerceAtLeast(0.001f)
            val r = (accR[i] / w).toInt().coerceIn(0, 255)
            val g = (accG[i] / w).toInt().coerceIn(0, 255)
            val b = (accB[i] / w).toInt().coerceIn(0, 255)
            outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val fused = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        fused.setPixels(outPixels, 0, width, 0, 0, width, height)
        return fused
    }
}
