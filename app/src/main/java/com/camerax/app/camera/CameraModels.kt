package com.camerax.app.camera

enum class CameraMode {
    PHOTO,
    VIDEO,
    NIGHT,
    PRO
}

enum class FlashMode {
    OFF,
    AUTO,
    ON,
    TORCH
}

enum class Lens {
    ULTRA_WIDE,
    WIDE,
    TELE
}

enum class FocusMode {
    AUTO,
    MACRO,
    MANUAL
}

enum class WhiteBalance {
    AUTO,
    DAYLIGHT,
    CLOUDY,
    TUNGSTEN,
    FLUORESCENT
}

data class ProSettings(
    val iso: Int? = null,
    val shutterNanos: Long? = null,
    val focusDistance: Float? = null,
    val whiteBalance: WhiteBalance = WhiteBalance.AUTO,
    val focusMode: FocusMode = FocusMode.AUTO
)

data class CameraUiState(
    val mode: CameraMode = CameraMode.PHOTO,
    val flash: FlashMode = FlashMode.OFF,
    val lens: Lens = Lens.WIDE,
    val zoomRatio: Float = 1f,
    val zoomDisplay: Float = 1f,
    val zoomLabel: String = "1.0",
    val recording: Boolean = false,
    val recordingMillis: Long = 0L,
    val filterId: String = "original",
    val livePhotoEnabled: Boolean = true,
    val gridEnabled: Boolean = false,
    val timerSeconds: Int = 0,
    val countdown: Int = 0,
    val emulatedUltraWide: Boolean = false,
    val levelEnabled: Boolean = false,
    val frontCamera: Boolean = false,
    val cameraReady: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val hasUltraWide: Boolean = false,
    val hasTele: Boolean = false,
    val focusMode: FocusMode = FocusMode.AUTO,
    val pro: ProSettings = ProSettings(),
    val capturing: Boolean = false,
    val lastSavedUri: String? = null,
    val errorMessage: String? = null
)
