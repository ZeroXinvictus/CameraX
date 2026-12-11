package com.camerax.app.engine

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlin.math.abs

class FrameAnalyzer(
    private val livePhotoEngine: LivePhotoEngine,
    private val isLivePhotoActive: () -> Boolean,
    private val isHistogramActive: () -> Boolean,
    private val isFocusPeakingActive: () -> Boolean,
    private val onMetrics: (histogram: FloatArray, focusScore: Float) -> Unit
) : ImageAnalysis.Analyzer {

    private var frameCounter = 0

    override fun analyze(image: ImageProxy) {
        try {
            frameCounter++
            if (isLivePhotoActive()) {
                livePhotoEngine.pushFrame(image)
            }

            if ((isHistogramActive() || isFocusPeakingActive()) && frameCounter % 3 == 0) {
                val yPlane = image.planes[0]
                val buffer = yPlane.buffer
                val rowStride = yPlane.rowStride
                val width = image.width
                val height = image.height
                val bins = IntArray(32)
                var totalSamples = 0
                var edgeAccumulator = 0L
                var edgeSamples = 0

                val stepY = (height / 48).coerceAtLeast(4)
                val stepX = (width / 48).coerceAtLeast(4)

                var y = stepY
                while (y < height - stepY) {
                    val rowOffset = y * rowStride
                    var x = stepX
                    while (x < width - stepX) {
                        val pos = rowOffset + x
                        if (pos + stepX < buffer.limit() && pos - stepX >= 0) {
                            val lum = buffer.get(pos).toInt() and 0xFF
                            bins[lum shr 3]++
                            totalSamples++

                            if (isFocusPeakingActive()) {
                                val right = buffer.get(pos + stepX).toInt() and 0xFF
                                val downPos = (y + stepY) * rowStride + x
                                if (downPos < buffer.limit()) {
                                    val down = buffer.get(downPos).toInt() and 0xFF
                                    val grad = abs(lum - right) + abs(lum - down)
                                    if (grad > 28) {
                                        edgeAccumulator += grad
                                    }
                                    edgeSamples++
                                }
                            }
                        }
                        x += stepX
                    }
                    y += stepY
                }

                val maxBin = bins.maxOrNull()?.coerceAtLeast(1) ?: 1
                val normalized = FloatArray(32) { i ->
                    (bins[i].toFloat() / maxBin.toFloat()).coerceIn(0f, 1f)
                }
                val focusScore = if (edgeSamples > 0) {
                    (edgeAccumulator.toFloat() / (edgeSamples * 42f)).coerceIn(0f, 1f)
                } else {
                    0f
                }
                onMetrics(normalized, focusScore)
            }
        } finally {
            image.close()
        }
    }
}
