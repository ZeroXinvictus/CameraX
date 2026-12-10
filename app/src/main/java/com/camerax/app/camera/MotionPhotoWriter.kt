package com.camerax.app.camera

import java.io.ByteArrayOutputStream

object MotionPhotoWriter {

    private const val XMP_HEADER = "http://ns.adobe.com/xap/1.0/"

    fun build(jpeg: ByteArray, video: ByteArray, presentationTimestampUs: Long): ByteArray {
        if (video.isEmpty()) return jpeg
        val stripped = stripXmp(jpeg)
        val xmp = buildXmp(video.size, presentationTimestampUs)
        val segment = buildXmpSegment(xmp)
        val out = ByteArrayOutputStream(stripped.size + segment.size + video.size)
        out.write(stripped, 0, 2)
        out.write(segment)
        out.write(stripped, 2, stripped.size - 2)
        out.write(video)
        return out.toByteArray()
    }

    fun stripXmp(jpeg: ByteArray): ByteArray {
        if (jpeg.size < 4) return jpeg
        val out = ByteArrayOutputStream(jpeg.size)
        var index = 2
        out.write(jpeg, 0, 2)
        while (index + 4 <= jpeg.size) {
            if ((jpeg[index].toInt() and 0xFF) != 0xFF) break
            val marker = jpeg[index + 1].toInt() and 0xFF
            if (marker == 0xD8 || marker == 0x01 || marker in 0xD0..0xD7) {
                out.write(jpeg, index, 2)
                index += 2
                continue
            }
            if (marker == 0xDA || marker == 0xD9) break
            val length = ((jpeg[index + 2].toInt() and 0xFF) shl 8) or (jpeg[index + 3].toInt() and 0xFF)
            if (length < 2) break
            val payloadStart = index + 4
            val payloadEnd = index + 2 + length
            if (payloadEnd > jpeg.size) break
            val isXmp = marker == 0xE1 && payloadEnd - payloadStart >= XMP_HEADER.length &&
                matches(jpeg, payloadStart, XMP_HEADER)
            if (!isXmp) {
                out.write(jpeg, index, payloadEnd - index)
            }
            index = payloadEnd
        }
        if (index < jpeg.size) {
            out.write(jpeg, index, jpeg.size - index)
        }
        return out.toByteArray()
    }

    private fun matches(data: ByteArray, start: Int, text: String): Boolean {
        for (i in text.indices) {
            if (data[start + i].toInt() and 0xFF != text[i].code) return false
        }
        return true
    }

    private fun buildXmpSegment(xmp: String): ByteArray {
        val payload = ByteArrayOutputStream()
        payload.write(XMP_HEADER.toByteArray(Charsets.US_ASCII))
        payload.write(0)
        payload.write(xmp.toByteArray(Charsets.UTF_8))
        var body = payload.toByteArray()
        if (body.size % 2 == 1) {
            val padded = ByteArray(body.size + 1)
            System.arraycopy(body, 0, padded, 0, body.size)
            body = padded
        }
        val length = body.size + 2
        val segment = ByteArrayOutputStream(body.size + 4)
        segment.write(0xFF)
        segment.write(0xE1)
        segment.write((length shr 8) and 0xFF)
        segment.write(length and 0xFF)
        segment.write(body)
        return segment.toByteArray()
    }

    private fun buildXmp(videoLength: Int, presentationTimestampUs: Long): String {
        return buildString {
            append("<x:xmpmeta xmlns:x=\"adobe:ns:meta/\" x:xmptk=\"CameraX 1.0\">")
            append("<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">")
            append("<rdf:Description rdf:about=\"\" ")
            append("xmlns:Container=\"http://ns.google.com/photos/1.0/container/\" ")
            append("xmlns:Camera=\"http://ns.google.com/photos/1.0/camera/\" ")
            append("xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\" ")
            append("Camera:MotionPhoto=\"1\" ")
            append("Camera:MotionPhotoVersion=\"1\" ")
            append("Camera:MotionPhotoPresentationTimestampUs=\"")
            append(presentationTimestampUs)
            append("\" ")
            append("GCamera:MicroVideo=\"1\" ")
            append("GCamera:MicroVideoVersion=\"1\" ")
            append("GCamera:MicroVideoOffset=\"0\" ")
            append("GCamera:MicroVideoPresentationTimestampUs=\"")
            append(presentationTimestampUs)
            append("\">")
            append("<Container:Directory><rdf:Seq>")
            append("<rdf:li rdf:parseType=\"Resource\">")
            append("<Container:Item Mime=\"image/jpeg\" Semantic=\"Primary\" Length=\"0\"/>")
            append("</rdf:li>")
            append("<rdf:li rdf:parseType=\"Resource\">")
            append("<Container:Item Mime=\"video/mp4\" Semantic=\"MotionPhoto\" Length=\"")
            append(videoLength)
            append("\"/>")
            append("</rdf:li>")
            append("</rdf:Seq></Container:Directory>")
            append("</rdf:Description></rdf:RDF></x:xmpmeta>")
        }
    }
}