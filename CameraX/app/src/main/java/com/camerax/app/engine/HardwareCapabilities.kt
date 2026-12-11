package com.camerax.app.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.Recorder
import com.camerax.app.model.DeviceCameraCapabilities
import com.camerax.app.model.VideoQualityMode

object HardwareCapabilities {

    @OptIn(ExperimentalCamera2Interop::class)
    fun probe(
        context: Context,
        camera: Camera,
        cameraProvider: ProcessCameraProvider,
        extensionsManager: ExtensionsManager?,
        isFront: Boolean
    ): DeviceCameraCapabilities {
        val info = camera.cameraInfo
        val c2Info = Camera2CameraInfo.from(info)
        val zoomState = info.zoomState.value
        var minZoom = zoomState?.minZoomRatio ?: 1.0f
        var maxZoom = zoomState?.maxZoomRatio ?: 4.0f

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val zoomRange = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
            if (zoomRange != null) {
                minZoom = minOf(minZoom, zoomRange.lower)
                maxZoom = maxOf(maxZoom, zoomRange.upper)
            }
        }

        val physicalUltraWideId = if (!isFront) findPhysicalUltraWideId(context) else null
        val hasHardwareUltraWide = minZoom <= 0.72f || physicalUltraWideId != null

        val selector = if (isFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val hasNightExt = runCatching {
            extensionsManager?.isExtensionAvailable(selector, ExtensionMode.NIGHT) == true
        }.getOrDefault(false)
        val hasHdrExt = runCatching {
            extensionsManager?.isExtensionAvailable(selector, ExtensionMode.HDR) == true
        }.getOrDefault(false)

        val videoStabModes = c2Info.getCameraCharacteristic(
            CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES
        ) ?: IntArray(0)
        val hasHardwareVideoStab = videoStabModes.any {
            it == CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    it == CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION)
        }

        val oisModes = c2Info.getCameraCharacteristic(
            CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION
        ) ?: IntArray(0)
        val hasOis = oisModes.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON)

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasGyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null

        val minFocusDist = c2Info.getCameraCharacteristic(
            CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
        ) ?: 0f
        val afModes = c2Info.getCameraCharacteristic(
            CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES
        ) ?: IntArray(0)
        val supportsManualFocus = minFocusDist > 0f && afModes.contains(CameraMetadata.CONTROL_AF_MODE_OFF)

        val isoRangeNative = c2Info.getCameraCharacteristic(
            CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE
        )
        val isoRange = if (isoRangeNative != null) {
            isoRangeNative.lower..isoRangeNative.upper
        } else {
            100..3200
        }

        val expState = info.exposureState
        val expRange = if (expState.isExposureCompensationSupported) {
            expState.exposureCompensationRange.lower..expState.exposureCompensationRange.upper
        } else {
            -4..4
        }
        val expStep = expState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f

        val videoCapabilities = Recorder.getVideoCapabilities(info)
        val supportedQualities = videoCapabilities.getSupportedQualities(
            androidx.camera.core.DynamicRange.SDR
        )
        val mappedQualities = buildList {
            if (supportedQualities.contains(Quality.UHD)) add(VideoQualityMode.UHD_4K)
            if (supportedQualities.contains(Quality.FHD)) add(VideoQualityMode.FHD_1080)
            if (supportedQualities.contains(Quality.HD)) add(VideoQualityMode.HD_720)
            if (isEmpty()) add(VideoQualityMode.HD_720)
        }

        return DeviceCameraCapabilities(
            hasHardwareUltraWide = hasHardwareUltraWide,
            physicalUltraWideCameraId = physicalUltraWideId,
            minZoomRatio = minZoom,
            maxZoomRatio = maxZoom.coerceAtLeast(2.0f),
            hasHardwareNightExtension = hasNightExt,
            hasHardwareHdrExtension = hasHdrExt,
            hasHardwareVideoStabilization = hasHardwareVideoStab,
            hasOpticalStabilization = hasOis,
            hasGyroscope = hasGyro,
            supportsManualFocus = supportsManualFocus,
            minimumFocusDistance = minFocusDist,
            isoRange = isoRange,
            exposureCompRange = expRange,
            exposureStep = expStep,
            supportedVideoQualities = mappedQualities,
            hasFlashUnit = info.hasFlashUnit()
        )
    }

    private fun findPhysicalUltraWideId(context: Context): String? {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
        return runCatching {
            val backCandidates = mutableListOf<Pair<String, Float>>()
            for (id in manager.cameraIdList) {
                val chars = manager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    val minFocal = focals?.minOrNull() ?: continue
                    backCandidates.add(id to minFocal)
                }
            }
            if (backCandidates.size >= 2) {
                val sorted = backCandidates.sortedBy { it.second }
                val widest = sorted.first()
                val primary = backCandidates.first()
                if (widest.first != primary.first && widest.second < primary.second * 0.78f) {
                    widest.first
                } else {
                    null
                }
            } else {
                null
            }
        }.getOrNull()
    }
}
