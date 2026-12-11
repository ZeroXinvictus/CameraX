package com.camerax.app.model

import android.net.Uri
import androidx.compose.ui.geometry.Offset

enum class CaptureMode(val label: String) {
    PHOTO("PHOTO"),
    VIDEO("VIDEO"),
    NIGHT("NIGHT"),
    DAY_HDR("DAY HDR"),
    PRO("PRO")
}

enum class FlashMode(val label: String) {
    OFF("OFF"),
    AUTO("AUTO"),
    ON("ON"),
    TORCH("TORCH")
}

enum class FocusMode(val label: String) {
    CONTINUOUS("AF-C"),
    LOCKED("AF-L"),
    MANUAL("MF"),
    MACRO("MACRO")
}

enum class GridMode(val label: String) {
    OFF("OFF"),
    RULE_OF_THIRDS("3x3"),
    GOLDEN_RATIO("PHI"),
    CROSSHAIR("CROSS")
}

enum class TimerMode(val seconds: Int, val label: String) {
    OFF(0, "OFF"),
    THREE(3, "3s"),
    FIVE(5, "5s"),
    TEN(10, "10s")
}

enum class AspectRatioMode(val label: String, val ratio: Float) {
    RATIO_4_3("4:3", 3f / 4f),
    RATIO_16_9("16:9", 9f / 16f),
    RATIO_1_1("1:1", 1f)
}

enum class VideoQualityMode(val label: String) {
    UHD_4K("4K"),
    FHD_1080("1080P"),
    HD_720("720P")
}

enum class WhiteBalanceMode(val label: String, val awbMode: Int) {
    AUTO("AUTO", 1),
    DAYLIGHT("DAY", 5),
    CLOUDY("CLD", 6),
    TUNGSTEN("TUNG", 2),
    FLUORESCENT("FLUO", 3)
}

enum class FilterPreset(
    val id: String,
    val label: String,
    val matrix: FloatArray,
    val vignetteStrength: Float = 0f,
    val sharpnessBoost: Float = 0.25f
) {
    NATURAL(
        id = "natural",
        label = "NATURAL",
        matrix = floatArrayOf(
            1.00f, 0.00f, 0.00f, 0f, 0f,
            0.00f, 1.00f, 0.00f, 0f, 0f,
            0.00f, 0.00f, 1.00f, 0f, 0f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0f,
        sharpnessBoost = 0.20f
    ),
    VIVID(
        id = "vivid",
        label = "VIVID",
        matrix = floatArrayOf(
            1.28f, -0.10f, -0.08f, 0f, 4f,
            -0.08f, 1.24f, -0.08f, 0f, 4f,
            -0.08f, -0.10f, 1.28f, 0f, 4f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.08f,
        sharpnessBoost = 0.35f
    ),
    CINEMATIC(
        id = "cinematic",
        label = "CINEMA",
        matrix = floatArrayOf(
            1.14f, 0.04f, -0.08f, 0f, -6f,
            -0.02f, 1.04f, 0.02f, 0f, -4f,
            -0.06f, 0.08f, 1.12f, 0f, 2f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.32f,
        sharpnessBoost = 0.30f
    ),
    TEAL_ORANGE(
        id = "teal_orange",
        label = "TEAL",
        matrix = floatArrayOf(
            1.22f, 0.05f, -0.14f, 0f, -4f,
            -0.03f, 1.02f, 0.06f, 0f, 0f,
            -0.12f, 0.14f, 1.15f, 0f, 8f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.26f,
        sharpnessBoost = 0.30f
    ),
    WARM_FILM(
        id = "warm_film",
        label = "FILM",
        matrix = floatArrayOf(
            1.16f, 0.06f, -0.04f, 0f, 10f,
            0.02f, 1.05f, -0.02f, 0f, 4f,
            -0.05f, -0.04f, 0.90f, 0f, -8f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.24f,
        sharpnessBoost = 0.22f
    ),
    MATTE(
        id = "matte",
        label = "MATTE",
        matrix = floatArrayOf(
            0.92f, 0.04f, 0.02f, 0f, 16f,
            0.02f, 0.92f, 0.03f, 0f, 15f,
            0.03f, 0.04f, 0.90f, 0f, 18f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.18f,
        sharpnessBoost = 0.18f
    ),
    FUJI_CLASSIC(
        id = "fuji",
        label = "CLASSIC",
        matrix = floatArrayOf(
            1.08f, -0.02f, -0.02f, 0f, 2f,
            -0.01f, 1.10f, 0.03f, 0f, 4f,
            -0.04f, 0.05f, 1.04f, 0f, -2f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.20f,
        sharpnessBoost = 0.28f
    ),
    MONOCHROME(
        id = "mono",
        label = "MONO",
        matrix = floatArrayOf(
            0.34f, 0.58f, 0.18f, 0f, -10f,
            0.34f, 0.58f, 0.18f, 0f, -10f,
            0.34f, 0.58f, 0.18f, 0f, -10f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        ),
        vignetteStrength = 0.28f,
        sharpnessBoost = 0.40f
    )
}

enum class ZoomPreset(val targetRatio: Float, val label: String) {
    ULTRA_WIDE(0.5f, "0.5"),
    WIDE(1.0f, "1.0"),
    TELE(2.0f, "2.0")
}

data class DeviceCameraCapabilities(
    val hasHardwareUltraWide: Boolean = false,
    val physicalUltraWideCameraId: String? = null,
    val minZoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 4.0f,
    val hasHardwareNightExtension: Boolean = false,
    val hasHardwareHdrExtension: Boolean = false,
    val hasHardwareVideoStabilization: Boolean = false,
    val hasOpticalStabilization: Boolean = false,
    val hasGyroscope: Boolean = false,
    val supportsManualFocus: Boolean = false,
    val minimumFocusDistance: Float = 0f,
    val isoRange: IntRange = 100..3200,
    val exposureCompRange: IntRange = -6..6,
    val exposureStep: Float = 0.33f,
    val supportedVideoQualities: List<VideoQualityMode> = listOf(VideoQualityMode.FHD_1080, VideoQualityMode.HD_720),
    val hasFlashUnit: Boolean = true
)

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val isVideo: Boolean,
    val isLivePhoto: Boolean,
    val dateAdded: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L
)

data class FocusReticleState(
    val position: Offset,
    val isLocked: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class CameraUiState(
    val captureMode: CaptureMode = CaptureMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val activeZoomPreset: ZoomPreset = ZoomPreset.WIDE,
    val currentZoomRatio: Float = 1.0f,
    val isUsingWideFallback: Boolean = false,
    val flashMode: FlashMode = FlashMode.AUTO,
    val isLivePhotoEnabled: Boolean = true,
    val isStabilizationEnabled: Boolean = true,
    val focusMode: FocusMode = FocusMode.CONTINUOUS,
    val manualFocusNormalized: Float = 0.5f,
    val exposureCompensationIndex: Int = 0,
    val manualIso: Int = 400,
    val useManualIso: Boolean = false,
    val whiteBalanceMode: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val selectedFilter: FilterPreset = FilterPreset.NATURAL,
    val isFilterDrawerOpen: Boolean = false,
    val gridMode: GridMode = GridMode.RULE_OF_THIRDS,
    val timerMode: TimerMode = TimerMode.OFF,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val videoQualityMode: VideoQualityMode = VideoQualityMode.FHD_1080,
    val isLevelerEnabled: Boolean = true,
    val isHistogramEnabled: Boolean = false,
    val isFocusPeakingEnabled: Boolean = false,
    val isClarityBoostEnabled: Boolean = true,
    val isMirrorFrontEnabled: Boolean = true,
    val isShutterSoundEnabled: Boolean = true,
    val isRecording: Boolean = false,
    val isPausedRecording: Boolean = false,
    val recordingDurationSec: Long = 0L,
    val isCapturing: Boolean = false,
    val captureProgressLabel: String? = null,
    val countdownValue: Int = 0,
    val focusReticle: FocusReticleState? = null,
    val tiltDegrees: Float = 0f,
    val isLevel: Boolean = false,
    val gyroOffsetX: Float = 0f,
    val gyroOffsetY: Float = 0f,
    val histogramBins: FloatArray = FloatArray(32),
    val focusPeakingScore: Float = 0f,
    val capabilities: DeviceCameraCapabilities = DeviceCameraCapabilities(),
    val latestMedia: MediaItem? = null,
    val statusBanner: String? = null,
    val isSettingsOpen: Boolean = false,
    val isGalleryOpen: Boolean = false
)
