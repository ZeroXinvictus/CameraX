package com.camerax.app.camera

import android.hardware.camera2.CameraCharacteristics
import android.util.Log
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector

data class LensOption(
    val cameraId: String,
    val equivalent35mm: Float,
    val isFront: Boolean,
    val selector: CameraSelector
)

data class LensPlan(
    val main: LensOption?,
    val ultraWide: LensOption?,
    val tele: LensOption?,
    val front: LensOption?,
    val all: List<LensOption>
) {
    val hasUltraWide: Boolean
        get() = ultraWide != null
    val hasTele: Boolean
        get() = tele != null
}

object LensPlanner {

    private const val TAG = "LensPlanner"

    fun plan(cameraInfos: List<CameraInfo>): LensPlan {
        val options = cameraInfos.mapNotNull { info ->
            val camera2 = Camera2CameraInfo.from(info)
            val id = camera2.getCameraId()
            val facing = camera2.getCameraCharacteristic(CameraCharacteristics.LENS_FACING)
            val isFront = facing == CameraCharacteristics.LENS_FACING_FRONT
            val sensorSize = camera2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val focals = camera2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            val focal = focals?.minOrNull() ?: return@mapNotNull null
            val widthMm = sensorSize?.width?.toFloat() ?: return@mapNotNull null
            val equivalent = if (widthMm > 0f) focal * 36f / widthMm else focal
            val selector = CameraSelector.Builder()
                .addCameraFilter { infos ->
                    infos.filter { candidate ->
                        runCatching { Camera2CameraInfo.from(candidate).getCameraId() == id }.getOrDefault(false)
                    }
                }
                .build()
            LensOption(id, equivalent, isFront, selector)
        }

        val back = options.filter { !it.isFront }.sortedBy { it.equivalent35mm }
        val front = options.filter { it.isFront }.maxByOrNull { it.equivalent35mm }
        val main = pickMain(back)
        val ultra = main?.let { base ->
            back.firstOrNull { it.equivalent35mm <= base.equivalent35mm * 0.72f }
        }
        val tele = main?.let { base ->
            back.filter { it.equivalent35mm >= base.equivalent35mm * 1.45f }
                .minByOrNull { it.equivalent35mm }
        }
        Log.i(TAG, "plan main=${main?.equivalent35mm} ultra=${ultra?.equivalent35mm} tele=${tele?.equivalent35mm}")
        return LensPlan(main, ultra, tele, front, options)
    }

    private fun pickMain(back: List<LensOption>): LensOption? {
        if (back.isEmpty()) return null
        val typical = back.filter { it.equivalent35mm in 20f..38f }
        if (typical.isNotEmpty()) return typical.minByOrNull { abs(it.equivalent35mm - 26f) }
        return back.minByOrNull { abs(it.equivalent35mm - 26f) }
    }

    private fun abs(value: Float): Float = if (value < 0f) -value else value
}