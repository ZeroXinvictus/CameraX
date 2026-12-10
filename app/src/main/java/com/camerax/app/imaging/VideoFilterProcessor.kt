package com.camerax.app.imaging

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.effect.RgbMatrix
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

object VideoFilterProcessor {

    fun supportsFilter(filterId: String): Boolean {
        return FilterEngine.filterById(filterId).id == filterId
    }

    fun process(
        context: Context,
        source: Uri,
        filterId: String,
        outputFile: File,
        onComplete: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (filterId == "original") {
            onError("no filter selected")
            return
        }
        val matrix = FilterRgbMatrix(filterId)
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(source))
            .setEffects(Effects(emptyList(), listOf(matrix)))
            .build()
        val sequence = EditedMediaItemSequence.Builder(edited).build()
        val composition = Composition.Builder(sequence).build()
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(androidx.media3.common.MimeTypes.VIDEO_H264)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(
                        composition: Composition,
                        exportResult: ExportResult
                    ) {
                        onComplete(outputFile)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        onError(exportException.message ?: "video export failed")
                    }
                },
            )
            .build()
        transformer.start(composition, outputFile.path)
    }

    private class FilterRgbMatrix(private val filterId: String) : RgbMatrix {
        override fun getMatrix(presentationTimeUs: Long, isIdentity: Boolean): FloatArray {
            return if (isIdentity) {
                IDENTITY
            } else {
                FilterEngine.colorMatrixValues(filterId)
            }
        }

        companion object {
            private val IDENTITY = floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }
    }
}