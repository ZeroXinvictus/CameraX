package com.camerax.app.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque

class LivePhotoEngine(private val context: Context) {

    private data class BufferedFrame(
        val nv12Data: ByteArray,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val timestampUs: Long
    )

    private val lock = Any()
    private val preBuffer = ArrayDeque<BufferedFrame>()
    private var postCaptureFrames: MutableList<BufferedFrame>? = null
    private var lastFrameCaptureMs = 0L
    private val maxPreFrames = 18
    private val minFrameIntervalMs = 70L

    fun pushFrame(image: ImageProxy) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastFrameCaptureMs < minFrameIntervalMs) return
        lastFrameCaptureMs = nowMs

        val width = image.width
        val height = image.height
        val nv12 = extractScaledNv12(image, width, height) ?: return
        val frame = BufferedFrame(
            nv12Data = nv12.first,
            width = nv12.second,
            height = nv12.third,
            rotationDegrees = image.imageInfo.rotationDegrees,
            timestampUs = nowMs * 1000L
        )

        synchronized(lock) {
            val activePost = postCaptureFrames
            if (activePost != null) {
                activePost.add(frame)
            } else {
                if (preBuffer.size >= maxPreFrames) {
                    preBuffer.removeFirst()
                }
                preBuffer.addLast(frame)
            }
        }
    }

    suspend fun captureMotionClip(): ByteArray? {
        val preSnapshot: List<BufferedFrame>
        val postList = mutableListOf<BufferedFrame>()
        synchronized(lock) {
            preSnapshot = preBuffer.toList()
            postCaptureFrames = postList
        }

        delay(1200L)

        val allFrames: List<BufferedFrame>
        synchronized(lock) {
            postCaptureFrames = null
            allFrames = preSnapshot + postList
        }

        if (allFrames.size < 6) return null
        return encodeFramesToMp4(allFrames)
    }

    fun clear() {
        synchronized(lock) {
            preBuffer.clear()
            postCaptureFrames = null
        }
    }

    private fun extractScaledNv12(image: ImageProxy, srcW: Int, srcH: Int): Triple<ByteArray, Int, Int>? {
        return runCatching {
            val targetW = if (srcW >= 640) 480 else (srcW and 0xFFFE)
            val targetH = if (srcH >= 480) 360 else (srcH and 0xFFFE)
            if (targetW < 16 || targetH < 16) return null

            val yPlane = image.planes[0]
            val uPlane = image.planes[1]
            val vPlane = image.planes[2]

            val yBuf = yPlane.buffer
            val uBuf = uPlane.buffer
            val vBuf = vPlane.buffer

            val yStride = yPlane.rowStride
            val uStride = uPlane.rowStride
            val vStride = vPlane.rowStride
            val uPixelStride = uPlane.pixelStride
            val vPixelStride = vPlane.pixelStride

            val outSize = targetW * targetH * 3 / 2
            val out = ByteArray(outSize)

            var outIdx = 0
            for (y in 0 until targetH) {
                val srcY = (y * srcH) / targetH
                val rowOff = srcY * yStride
                for (x in 0 until targetW) {
                    val srcX = (x * srcW) / targetW
                    val pos = rowOff + srcX
                    out[outIdx++] = if (pos < yBuf.limit()) yBuf.get(pos) else 0
                }
            }

            val halfW = targetW / 2
            val halfH = targetH / 2
            val srcHalfW = srcW / 2
            val srcHalfH = srcH / 2
            for (y in 0 until halfH) {
                val srcY = (y * srcHalfH) / halfH
                val uRow = srcY * uStride
                val vRow = srcY * vStride
                for (x in 0 until halfW) {
                    val srcX = (x * srcHalfW) / halfW
                    val uPos = uRow + srcX * uPixelStride
                    val vPos = vRow + srcX * vPixelStride
                    out[outIdx++] = if (uPos < uBuf.limit()) uBuf.get(uPos) else 128.toByte()
                    out[outIdx++] = if (vPos < vBuf.limit()) vBuf.get(vPos) else 128.toByte()
                }
            }
            Triple(out, targetW, targetH)
        }.getOrNull()
    }

    private fun encodeFramesToMp4(frames: List<BufferedFrame>): ByteArray? {
        val first = frames.first()
        val width = first.width
        val height = first.height
        val tempFile = File(context.cacheDir, "live_tmp_${System.currentTimeMillis()}.mp4")
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null

        return try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
                )
                setInteger(MediaFormat.KEY_BIT_RATE, 2_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 15)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer.setOrientationHint(first.rotationDegrees)

            val bufferInfo = MediaCodec.BufferInfo()
            var trackIndex = -1
            var muxerStarted = false
            val frameDurationUs = 66_666L

            for (index in frames.indices) {
                val frame = frames[index]
                if (frame.width != width || frame.height != height) continue

                val inIndex = codec.dequeueInputBuffer(15_000L)
                if (inIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inIndex)
                    inputBuffer?.clear()
                    inputBuffer?.put(frame.nv12Data)
                    val pts = index * frameDurationUs
                    val flags = if (index == frames.lastIndex) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                    codec.queueInputBuffer(inIndex, 0, frame.nv12Data.size, pts, flags)
                }

                var draining = true
                while (draining) {
                    val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> draining = false
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIndex >= 0 -> {
                            val encoded = codec.getOutputBuffer(outIndex)
                            if (encoded != null && bufferInfo.size > 0 && muxerStarted &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                draining = false
                            }
                        }
                    }
                }
            }

            if (muxerStarted) {
                muxer.stop()
            }
            if (tempFile.exists() && tempFile.length() > 512) {
                tempFile.readBytes()
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { muxer?.release() }
            runCatching { tempFile.delete() }
        }
    }

    companion object {
        private val MP4_SIGNATURE = byteArrayOf(0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70)
        private val FTYP_MARKER = "ftyp".toByteArray(StandardCharsets.US_ASCII)

        fun buildMotionPhotoJpeg(jpegBytes: ByteArray, mp4Bytes: ByteArray): ByteArray {
            if (jpegBytes.size < 4 || jpegBytes[0] != 0xFF.toByte() || jpegBytes[1] != 0xD8.toByte()) {
                return jpegBytes
            }
            val xmpXml = buildMotionPhotoXmp(mp4Bytes.size)
            val xmpHeader = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(StandardCharsets.UTF_8)
            val xmpBody = xmpXml.toByteArray(StandardCharsets.UTF_8)
            val segmentLength = xmpHeader.size + xmpBody.size + 2

            val out = ByteArrayOutputStream(jpegBytes.size + segmentLength + mp4Bytes.size + 16)
            out.write(0xFF)
            out.write(0xD8)
            out.write(0xFF)
            out.write(0xE1)
            out.write((segmentLength shr 8) and 0xFF)
            out.write(segmentLength and 0xFF)
            out.write(xmpHeader)
            out.write(xmpBody)
            out.write(jpegBytes, 2, jpegBytes.size - 2)
            out.write(mp4Bytes)
            return out.toByteArray()
        }

        private fun buildMotionPhotoXmp(mp4Length: Int): String {
            return """<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="CameraX">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about=""
    xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
    xmlns:Container="http://ns.google.com/photos/1.0/container/"
    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
    GCamera:MotionPhoto="1"
    GCamera:MotionPhotoVersion="1"
    GCamera:MotionPhotoPresentationTimestampUs="1200000"
    GCamera:MicroVideo="1"
    GCamera:MicroVideoVersion="1"
    GCamera:MicroVideoOffset="$mp4Length"
    GCamera:MicroVideoPresentationTimestampUs="1200000">
   <Container:Directory>
    <rdf:Seq>
     <rdf:li rdf:parseType="Resource">
      <Container:Item
        Item:Mime="image/jpeg"
        Item:Semantic="Primary"/>
     </rdf:li>
     <rdf:li rdf:parseType="Resource">
      <Container:Item
        Item:Mime="video/mp4"
        Item:Semantic="MotionPhoto"
        Item:Length="$mp4Length"/>
     </rdf:li>
    </rdf:Seq>
   </Container:Directory>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>"""
        }

        fun extractEmbeddedMp4(context: Context, fullBytes: ByteArray): File? {
            var mp4Start = -1
            for (i in 100 until fullBytes.size - 12) {
                if (fullBytes[i] == FTYP_MARKER[0] &&
                    fullBytes[i + 1] == FTYP_MARKER[1] &&
                    fullBytes[i + 2] == FTYP_MARKER[2] &&
                    fullBytes[i + 3] == FTYP_MARKER[3]
                ) {
                    val candidate = i - 4
                    if (candidate >= 0) {
                        mp4Start = candidate
                        break
                    }
                }
            }
            if (mp4Start < 0) return null
            val outFile = File(context.cacheDir, "motion_play_${System.currentTimeMillis()}.mp4")
            outFile.outputStream().use { stream ->
                stream.write(fullBytes, mp4Start, fullBytes.size - mp4Start)
            }
            return outFile
        }
    }
}
