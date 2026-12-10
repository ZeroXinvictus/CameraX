package com.camerax.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoWriterTest {

    private fun jpegWithXmp(xmpPayload: String): ByteArray {
        val header = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
        val body = byteArrayOf(0xFF.toByte(), 0xDB.toByte(), 0x00, 0x04, 0x00, 0x00)
        val marker = xmpPayload.toByteArray(Charsets.US_ASCII)
        val length = marker.size + 2
        val segment = ByteArray(length + 2)
        segment[0] = 0xFF.toByte()
        segment[1] = 0xE1.toByte()
        segment[2] = ((length shr 8) and 0xFF).toByte()
        segment[3] = (length and 0xFF).toByte()
        marker.copyInto(segment, 4)
        val trailer = byteArrayOf(0xFF.toByte(), 0xD9.toByte())
        return header + body + segment + trailer
    }

    @Test
    fun buildAppendsVideoAfterImage() {
        val jpeg = jpegWithXmp("http://ns.adobe.com/xap/1.0/OLD")
        val video = ByteArray(64) { index -> (index and 0xFF).toByte() }
        val result = MotionPhotoWriter.build(jpeg, video, 1234L)

        assertEquals(0xFF.toByte(), result[0])
        assertEquals(0xD8.toByte(), result[1])

        val videoStart = result.size - video.size
        for (index in video.indices) {
            assertEquals(video[index], result[videoStart + index])
        }
    }

    @Test
    fun buildInjectsContainerXmp() {
        val jpeg = jpegWithXmp("http://ns.adobe.com/xap/1.0/OLD")
        val video = ByteArray(128) { 7 }
        val result = MotionPhotoWriter.build(jpeg, video, 500L)
        val text = String(result, Charsets.ISO_8859_1)

        assertTrue(text.contains("Container:Directory"))
        assertTrue(text.contains("Semantic=\"Primary\""))
        assertTrue(text.contains("Semantic=\"MotionPhoto\""))
        assertTrue(text.contains("Mime=\"video/mp4\""))
        assertTrue(text.contains("Camera:MotionPhoto=\"1\""))
        assertTrue(text.contains("MotionPhotoPresentationTimestampUs=\"500\""))
        assertTrue(text.contains("Length=\"${video.size}\""))
        assertTrue(!text.contains("OLD"))
    }

    @Test
    fun buildWithoutVideoReturnsOriginal() {
        val jpeg = jpegWithXmp("http://ns.adobe.com/xap/1.0/OLD")
        val result = MotionPhotoWriter.build(jpeg, ByteArray(0), 0L)
        assertEquals(jpeg.size, result.size)
    }

    @Test
    fun stripXmpRemovesExistingSegment() {
        val jpeg = jpegWithXmp("http://ns.adobe.com/xap/1.0/OLD")
        val stripped = MotionPhotoWriter.stripXmp(jpeg)
        val text = String(stripped, Charsets.ISO_8859_1)
        assertTrue(!text.contains("OLD"))
        assertEquals(0xFF.toByte(), stripped[0])
        assertEquals(0xD8.toByte(), stripped[1])
    }
}