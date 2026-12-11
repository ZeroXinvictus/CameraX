package com.camerax.app.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.MediaActionSound
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraFilter
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.ui.geometry.Offset
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.camerax.app.model.AspectRatioMode
import com.camerax.app.model.CameraUiState
import com.camerax.app.model.CaptureMode
import com.camerax.app.model.FilterPreset
import com.camerax.app.model.FlashMode
import com.camerax.app.model.FocusMode
import com.camerax.app.model.FocusReticleState
import com.camerax.app.model.GridMode
import com.camerax.app.model.TimerMode
import com.camerax.app.model.VideoQualityMode
import com.camerax.app.model.WhiteBalanceMode
import com.camerax.app.model.ZoomPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class CameraController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val mediaSound = MediaActionSound()

    val mediaRepository = MediaStoreRepository(context)
    val livePhotoEngine = LivePhotoEngine(context)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var camera: Camera? = null
    private var previewUseCase: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var activeRecording: Recording? = null
    private var lifecycleOwner: LifecycleOwner? = null
    private var previewView: PreviewView? = null
    private var usePhysicalUltraWideId: String? = null
    private var bannerJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var countdownJob: Job? = null

    private val gyroStabilizer = GyroStabilizer(context) { tilt, isLevel, ox, oy ->
        val state = _uiState.value
        val useGyroOffset = state.isStabilizationEnabled &&
            !state.capabilities.hasHardwareVideoStabilization &&
            (state.captureMode == CaptureMode.VIDEO || state.isRecording)
        _uiState.update {
            it.copy(
                tiltDegrees = tilt,
                isLevel = isLevel,
                gyroOffsetX = if (useGyroOffset) ox else 0f,
                gyroOffsetY = if (useGyroOffset) oy else 0f
            )
        }
    }

    init {
        runCatching {
            mediaSound.load(MediaActionSound.SHUTTER_CLICK)
            mediaSound.load(MediaActionSound.START_VIDEO_RECORDING)
            mediaSound.load(MediaActionSound.STOP_VIDEO_RECORDING)
        }
        refreshLatestMedia()
    }

    fun startSensors() {
        gyroStabilizer.start()
    }

    fun stopSensors() {
        gyroStabilizer.stop()
    }

    fun bind(owner: LifecycleOwner, view: PreviewView) {
        lifecycleOwner = owner
        previewView = view
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            cameraProvider = provider
            val extFuture = ExtensionsManager.getInstanceAsync(context, provider)
            extFuture.addListener({
                extensionsManager = runCatching { extFuture.get() }.getOrNull()
                rebindCamera()
            }, ContextCompat.getMainExecutor(context))
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun rebindCamera() {
        val provider = cameraProvider ?: return
        val owner = lifecycleOwner ?: return
        val view = previewView ?: return
        val state = _uiState.value

        runCatching {
            provider.unbindAll()

            val baseSelector = buildCameraSelector(state.isFrontCamera, usePhysicalUltraWideId)
            val resolvedSelector = resolveExtensionSelector(baseSelector, state.captureMode)

            val aspectStrategy = when (state.aspectRatioMode) {
                AspectRatioMode.RATIO_16_9 -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                else -> AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
            }
            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(aspectStrategy)
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                .build()

            val previewBuilder = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
            if (state.isStabilizationEnabled) {
                runCatching { previewBuilder.setPreviewStabilizationEnabled(true) }
            }
            val preview = previewBuilder.build().also {
                it.surfaceProvider = view.surfaceProvider
            }
            previewUseCase = preview

            val captureFlash = when (state.flashMode) {
                FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                else -> ImageCapture.FLASH_MODE_OFF
            }
            val imgCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setResolutionSelector(resolutionSelector)
                .setFlashMode(captureFlash)
                .setJpegQuality(98)
                .build()
            imageCapture = imgCapture

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
            analysis.setAnalyzer(
                cameraExecutor,
                FrameAnalyzer(
                    livePhotoEngine = livePhotoEngine,
                    isLivePhotoActive = {
                        val s = _uiState.value
                        s.isLivePhotoEnabled && s.captureMode == CaptureMode.PHOTO && !s.isRecording
                    },
                    isHistogramActive = { _uiState.value.isHistogramEnabled },
                    isFocusPeakingActive = { _uiState.value.isFocusPeakingEnabled },
                    onMetrics = { bins, focusScore ->
                        _uiState.update { it.copy(histogramBins = bins, focusPeakingScore = focusScore) }
                    }
                )
            )
            imageAnalysis = analysis

            val boundCamera = if (state.captureMode == CaptureMode.VIDEO) {
                val quality = when (state.videoQualityMode) {
                    VideoQualityMode.UHD_4K -> Quality.UHD
                    VideoQualityMode.FHD_1080 -> Quality.FHD
                    VideoQualityMode.HD_720 -> Quality.HD
                }
                val qualitySelector = QualitySelector.fromOrderedList(
                    listOf(quality, Quality.FHD, Quality.HD),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                )
                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .build()
                val videoBuilder = VideoCapture.Builder(recorder)
                if (state.isStabilizationEnabled) {
                    runCatching { videoBuilder.setVideoStabilizationEnabled(true) }
                }
                val vidCapture = videoBuilder.build()
                videoCapture = vidCapture

                runCatching {
                    provider.bindToLifecycle(owner, resolvedSelector, preview, vidCapture, analysis)
                }.getOrElse {
                    provider.bindToLifecycle(owner, baseSelector, preview, vidCapture)
                }
            } else {
                videoCapture = null
                runCatching {
                    provider.bindToLifecycle(owner, resolvedSelector, preview, imgCapture, analysis)
                }.getOrElse {
                    provider.bindToLifecycle(owner, baseSelector, preview, imgCapture)
                }
            }

            camera = boundCamera
            val caps = HardwareCapabilities.probe(
                context = context,
                camera = boundCamera,
                cameraProvider = provider,
                extensionsManager = extensionsManager,
                isFront = state.isFrontCamera
            )
            _uiState.update { current ->
                val safeQuality = if (caps.supportedVideoQualities.contains(current.videoQualityMode)) {
                    current.videoQualityMode
                } else {
                    caps.supportedVideoQualities.first()
                }
                current.copy(
                    capabilities = caps,
                    videoQualityMode = safeQuality,
                    manualIso = current.manualIso.coerceIn(caps.isoRange.first, caps.isoRange.last)
                )
            }

            applyCamera2OpticalSettings()
            applyTorchState()
            applyZoomAfterBind()
        }.onFailure { err ->
            showBanner("Camera rebind fallback: ${err.localizedMessage ?: "active"}")
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun buildCameraSelector(isFront: Boolean, physicalId: String?): CameraSelector {
        if (!isFront && physicalId != null) {
            return CameraSelector.Builder()
                .addCameraFilter(CameraFilter { infos ->
                    val matched = infos.filter { Camera2CameraInfo.from(it).cameraId == physicalId }
                    matched.ifEmpty { infos }
                })
                .build()
        }
        return if (isFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    }

    private fun resolveExtensionSelector(base: CameraSelector, mode: CaptureMode): CameraSelector {
        val ext = extensionsManager ?: return base
        val targetExt = when (mode) {
            CaptureMode.NIGHT -> ExtensionMode.NIGHT
            CaptureMode.DAY_HDR -> ExtensionMode.HDR
            else -> return base
        }
        return if (runCatching { ext.isExtensionAvailable(base, targetExt) }.getOrDefault(false)) {
            ext.getExtensionEnabledCameraSelector(base, targetExt)
        } else {
            base
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyCamera2OpticalSettings() {
        val cam = camera ?: return
        val state = _uiState.value
        val c2Control = Camera2CameraControl.from(cam.cameraControl)
        val builder = CaptureRequestOptions.Builder()

        builder.setCaptureRequestOption(
            CaptureRequest.EDGE_MODE,
            CameraMetadata.EDGE_MODE_HIGH_QUALITY
        )
        builder.setCaptureRequestOption(
            CaptureRequest.NOISE_REDUCTION_MODE,
            CameraMetadata.NOISE_REDUCTION_MODE_HIGH_QUALITY
        )
        builder.setCaptureRequestOption(
            CaptureRequest.CONTROL_AWB_MODE,
            state.whiteBalanceMode.awbMode
        )

        if (state.isStabilizationEnabled) {
            if (state.capabilities.hasOpticalStabilization) {
                builder.setCaptureRequestOption(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
                )
            }
            if (state.capabilities.hasHardwareVideoStabilization) {
                val stabMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION
                } else {
                    CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON
                }
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    stabMode
                )
            }
        }

        when (state.focusMode) {
            FocusMode.MANUAL -> {
                if (state.capabilities.supportsManualFocus && state.capabilities.minimumFocusDistance > 0f) {
                    val dist = (1f - state.manualFocusNormalized) * state.capabilities.minimumFocusDistance
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_OFF
                    )
                    builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, dist)
                }
            }
            FocusMode.MACRO -> {
                if (state.capabilities.supportsManualFocus && state.capabilities.minimumFocusDistance > 0f) {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_OFF
                    )
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_FOCUS_DISTANCE,
                        state.capabilities.minimumFocusDistance * 0.92f
                    )
                } else {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_MACRO
                    )
                }
            }
            FocusMode.CONTINUOUS -> {
                val afMode = if (state.captureMode == CaptureMode.VIDEO) {
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                } else {
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                }
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, afMode)
            }
            FocusMode.LOCKED -> {
            }
        }

        if (state.captureMode == CaptureMode.PRO && state.useManualIso) {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CameraMetadata.CONTROL_AE_MODE_OFF
            )
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, state.manualIso)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, 16_666_666L)
        } else {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CameraMetadata.CONTROL_AE_MODE_ON
            )
            val clampedEv = state.exposureCompensationIndex.coerceIn(
                state.capabilities.exposureCompRange.first,
                state.capabilities.exposureCompRange.last
            )
            runCatching { cam.cameraControl.setExposureCompensationIndex(clampedEv) }
        }

        runCatching { c2Control.setCaptureRequestOptions(builder.build()) }
    }

    private fun applyTorchState() {
        val cam = camera ?: return
        val enableTorch = _uiState.value.flashMode == FlashMode.TORCH && cam.cameraInfo.hasFlashUnit()
        runCatching { cam.cameraControl.enableTorch(enableTorch) }
    }

    private fun applyZoomAfterBind() {
        val cam = camera ?: return
        val state = _uiState.value
        val target = if (usePhysicalUltraWideId != null && state.activeZoomPreset == ZoomPreset.ULTRA_WIDE) {
            1.0f
        } else {
            state.currentZoomRatio.coerceIn(state.capabilities.minZoomRatio, state.capabilities.maxZoomRatio)
        }
        runCatching { cam.cameraControl.setZoomRatio(target) }
    }

    fun selectMode(mode: CaptureMode) {
        if (_uiState.value.isRecording || _uiState.value.isCapturing) return
        _uiState.update { it.copy(captureMode = mode) }
        rebindCamera()
        when (mode) {
            CaptureMode.NIGHT -> {
                val engineLabel = if (_uiState.value.capabilities.hasHardwareNightExtension) {
                    "Night Engine Hardware"
                } else {
                    "Night Multi-Frame Stack Engine"
                }
                showBanner(engineLabel)
            }
            CaptureMode.DAY_HDR -> {
                val engineLabel = if (_uiState.value.capabilities.hasHardwareHdrExtension) {
                    "Day HDR Hardware"
                } else {
                    "Day Exposure-Fusion HDR"
                }
                showBanner(engineLabel)
            }
            else -> {
            }
        }
    }

    fun selectZoomPreset(preset: ZoomPreset) {
        val state = _uiState.value
        val caps = state.capabilities
        if (preset == ZoomPreset.ULTRA_WIDE) {
            if (caps.minZoomRatio <= 0.72f) {
                if (usePhysicalUltraWideId != null) {
                    usePhysicalUltraWideId = null
                    _uiState.update {
                        it.copy(
                            activeZoomPreset = preset,
                            currentZoomRatio = 0.5f.coerceAtLeast(caps.minZoomRatio),
                            isUsingWideFallback = false
                        )
                    }
                    rebindCamera()
                } else {
                    val ratio = 0.5f.coerceAtLeast(caps.minZoomRatio)
                    camera?.cameraControl?.setZoomRatio(ratio)
                    _uiState.update {
                        it.copy(
                            activeZoomPreset = preset,
                            currentZoomRatio = ratio,
                            isUsingWideFallback = false
                        )
                    }
                }
            } else if (caps.physicalUltraWideCameraId != null && !state.isFrontCamera) {
                usePhysicalUltraWideId = caps.physicalUltraWideCameraId
                _uiState.update {
                    it.copy(
                        activeZoomPreset = preset,
                        currentZoomRatio = 0.5f,
                        isUsingWideFallback = false
                    )
                }
                rebindCamera()
                showBanner("Ultrawide Physical Lens Active")
            } else {
                camera?.cameraControl?.setZoomRatio(caps.minZoomRatio)
                val needRebind = state.aspectRatioMode != AspectRatioMode.RATIO_16_9
                _uiState.update {
                    it.copy(
                        activeZoomPreset = preset,
                        currentZoomRatio = 0.5f,
                        isUsingWideFallback = true,
                        aspectRatioMode = AspectRatioMode.RATIO_16_9
                    )
                }
                if (needRebind) rebindCamera()
                showBanner("Wide Full-FOV Fallback Active")
            }
            return
        }

        val wasPhysical = usePhysicalUltraWideId != null
        usePhysicalUltraWideId = null
        val target = preset.targetRatio.coerceIn(caps.minZoomRatio, caps.maxZoomRatio)
        _uiState.update {
            it.copy(
                activeZoomPreset = preset,
                currentZoomRatio = target,
                isUsingWideFallback = false
            )
        }
        if (wasPhysical) {
            rebindCamera()
        } else {
            camera?.cameraControl?.setZoomRatio(target)
        }
    }

    fun onPinchZoom(scaleFactor: Float) {
        val state = _uiState.value
        val caps = state.capabilities
        val next = (state.currentZoomRatio * scaleFactor).coerceIn(caps.minZoomRatio, caps.maxZoomRatio)
        camera?.cameraControl?.setZoomRatio(next)
        val preset = when {
            next < 0.85f -> ZoomPreset.ULTRA_WIDE
            next >= 1.75f -> ZoomPreset.TELE
            else -> ZoomPreset.WIDE
        }
        _uiState.update {
            it.copy(
                currentZoomRatio = next,
                activeZoomPreset = preset,
                isUsingWideFallback = false
            )
        }
    }

    fun toggleCameraFacing() {
        if (_uiState.value.isRecording) return
        usePhysicalUltraWideId = null
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                activeZoomPreset = ZoomPreset.WIDE,
                currentZoomRatio = 1.0f,
                isUsingWideFallback = false
            )
        }
        rebindCamera()
    }

    fun cycleFlashMode() {
        val next = when (_uiState.value.flashMode) {
            FlashMode.OFF -> FlashMode.AUTO
            FlashMode.AUTO -> FlashMode.ON
            FlashMode.ON -> FlashMode.TORCH
            FlashMode.TORCH -> FlashMode.OFF
        }
        _uiState.update { it.copy(flashMode = next) }
        imageCapture?.flashMode = when (next) {
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
        applyTorchState()
        showBanner("Flash: ${next.label}")
    }

    fun toggleLivePhoto() {
        val next = !_uiState.value.isLivePhotoEnabled
        if (!next) livePhotoEngine.clear()
        _uiState.update { it.copy(isLivePhotoEnabled = next) }
        showBanner(if (next) "Live Photo ON" else "Live Photo OFF")
    }

    fun toggleStabilization() {
        val next = !_uiState.value.isStabilizationEnabled
        _uiState.update { it.copy(isStabilizationEnabled = next) }
        rebindCamera()
        val label = when {
            !next -> "Stabilization OFF"
            _uiState.value.capabilities.hasHardwareVideoStabilization -> "Hardware EIS/OIS ON"
            else -> "Gyro Software Stabilization ON"
        }
        showBanner(label)
    }

    fun cycleFocusMode() {
        val next = when (_uiState.value.focusMode) {
            FocusMode.CONTINUOUS -> FocusMode.MANUAL
            FocusMode.MANUAL -> FocusMode.MACRO
            FocusMode.MACRO -> FocusMode.CONTINUOUS
            FocusMode.LOCKED -> FocusMode.CONTINUOUS
        }
        _uiState.update { it.copy(focusMode = next) }
        applyCamera2OpticalSettings()
        showBanner("Focus: ${next.label}")
    }

    fun setManualFocus(normalized: Float) {
        _uiState.update {
            it.copy(
                focusMode = FocusMode.MANUAL,
                manualFocusNormalized = normalized.coerceIn(0f, 1f)
            )
        }
        applyCamera2OpticalSettings()
    }

    fun setExposureCompensation(index: Int) {
        val range = _uiState.value.capabilities.exposureCompRange
        val clamped = index.coerceIn(range.first, range.last)
        _uiState.update { it.copy(exposureCompensationIndex = clamped, useManualIso = false) }
        applyCamera2OpticalSettings()
    }

    fun setManualIso(iso: Int) {
        val range = _uiState.value.capabilities.isoRange
        _uiState.update {
            it.copy(
                manualIso = iso.coerceIn(range.first, range.last),
                useManualIso = true
            )
        }
        applyCamera2OpticalSettings()
    }

    fun resetAutoIso() {
        _uiState.update { it.copy(useManualIso = false) }
        applyCamera2OpticalSettings()
    }

    fun setWhiteBalance(wb: WhiteBalanceMode) {
        _uiState.update { it.copy(whiteBalanceMode = wb) }
        applyCamera2OpticalSettings()
    }

    fun selectFilter(preset: FilterPreset) {
        _uiState.update { it.copy(selectedFilter = preset) }
    }

    fun toggleFilterDrawer() {
        _uiState.update { it.copy(isFilterDrawerOpen = !it.isFilterDrawerOpen) }
    }

    fun cycleTimerMode() {
        val values = TimerMode.entries
        val next = values[(values.indexOf(_uiState.value.timerMode) + 1) % values.size]
        _uiState.update { it.copy(timerMode = next) }
        showBanner("Timer: ${next.label}")
    }

    fun cycleAspectRatio() {
        val values = AspectRatioMode.entries
        val next = values[(values.indexOf(_uiState.value.aspectRatioMode) + 1) % values.size]
        _uiState.update { it.copy(aspectRatioMode = next, isUsingWideFallback = false) }
        rebindCamera()
        showBanner("Aspect: ${next.label}")
    }

    fun cycleVideoQuality() {
        val supported = _uiState.value.capabilities.supportedVideoQualities
        if (supported.size <= 1) return
        val idx = supported.indexOf(_uiState.value.videoQualityMode).coerceAtLeast(0)
        val next = supported[(idx + 1) % supported.size]
        _uiState.update { it.copy(videoQualityMode = next) }
        rebindCamera()
        showBanner("Video: ${next.label}")
    }

    fun setGridMode(mode: GridMode) {
        _uiState.update { it.copy(gridMode = mode) }
    }

    fun setLevelerEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isLevelerEnabled = enabled) }
    }

    fun setHistogramEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isHistogramEnabled = enabled) }
    }

    fun setFocusPeakingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isFocusPeakingEnabled = enabled) }
    }

    fun setClarityBoostEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isClarityBoostEnabled = enabled) }
    }

    fun setMirrorFrontEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isMirrorFrontEnabled = enabled) }
    }

    fun setShutterSoundEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isShutterSoundEnabled = enabled) }
    }

    fun setSettingsOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open) }
    }

    fun setGalleryOpen(open: Boolean) {
        if (open) refreshLatestMedia()
        _uiState.update { it.copy(isGalleryOpen = open) }
    }

    fun tapToFocus(offset: Offset, lockFocus: Boolean) {
        val view = previewView ?: return
        val cam = camera ?: return
        val point = view.meteringPointFactory.createPoint(offset.x, offset.y)
        val actionBuilder = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
        if (lockFocus) {
            actionBuilder.disableAutoCancel()
        } else {
            actionBuilder.setAutoCancelDuration(4, TimeUnit.SECONDS)
        }
        cam.cameraControl.startFocusAndMetering(actionBuilder.build())
        _uiState.update {
            it.copy(
                focusMode = if (lockFocus) FocusMode.LOCKED else FocusMode.CONTINUOUS,
                focusReticle = FocusReticleState(offset, isLocked = lockFocus)
            )
        }
        if (lockFocus) {
            showBanner("AE/AF LOCKED")
        }
        scope.launch {
            delay(2600L)
            if (!lockFocus) {
                _uiState.update { state ->
                    if (state.focusReticle?.isLocked == false) state.copy(focusReticle = null) else state
                }
            }
        }
    }

    fun onShutterPressed() {
        val state = _uiState.value
        if (state.captureMode == CaptureMode.VIDEO) {
            if (state.isRecording) stopVideoRecording() else startVideoRecording()
            return
        }
        if (state.isCapturing) return

        if (state.timerMode != TimerMode.OFF && countdownJob == null) {
            countdownJob = scope.launch {
                for (sec in state.timerMode.seconds downTo 1) {
                    _uiState.update { it.copy(countdownValue = sec) }
                    delay(1000L)
                }
                _uiState.update { it.copy(countdownValue = 0) }
                countdownJob = null
                executePhotoCapture()
            }
        } else {
            executePhotoCapture()
        }
    }

    private fun executePhotoCapture() {
        val state = _uiState.value
        val imgCap = imageCapture ?: return
        _uiState.update { it.copy(isCapturing = true) }

        if (state.isShutterSoundEnabled) {
            runCatching { mediaSound.play(MediaActionSound.SHUTTER_CLICK) }
        }

        scope.launch {
            try {
                when {
                    state.captureMode == CaptureMode.NIGHT && !state.capabilities.hasHardwareNightExtension -> {
                        captureSoftwareNight(imgCap, state)
                    }
                    state.captureMode == CaptureMode.DAY_HDR && !state.capabilities.hasHardwareHdrExtension -> {
                        captureSoftwareDayHdr(imgCap, state)
                    }
                    else -> {
                        captureStandardOrLive(imgCap, state)
                    }
                }
                refreshLatestMedia()
            } catch (err: Throwable) {
                showBanner("Capture failed: ${err.localizedMessage ?: "retry"}")
            } finally {
                _uiState.update { it.copy(isCapturing = false, captureProgressLabel = null) }
            }
        }
    }

    private suspend fun captureStandardOrLive(imgCap: ImageCapture, state: CameraUiState) {
        val shouldRecordLive = state.isLivePhotoEnabled && state.captureMode == CaptureMode.PHOTO
        val captured = takeSingleBitmap(imgCap) ?: return
        val liveMp4 = if (shouldRecordLive) {
            _uiState.update { it.copy(captureProgressLabel = "LIVE") }
            withContext(Dispatchers.Default) { livePhotoEngine.captureMotionClip() }
        } else {
            null
        }

        withContext(Dispatchers.Default) {
            val processed = FilterEngine.processCapturedBitmap(
                source = captured.first,
                rotationDegrees = captured.second,
                mirrorHorizontal = state.isFrontCamera && state.isMirrorFrontEnabled,
                aspectRatioMode = state.aspectRatioMode,
                filterPreset = state.selectedFilter,
                applyClarity = state.isClarityBoostEnabled
            )
            mediaRepository.savePhoto(
                bitmap = processed,
                motionMp4Bytes = liveMp4,
                modeTag = if (state.captureMode == CaptureMode.NIGHT) "NIGHT" else "IMG"
            )
            if (processed !== captured.first) processed.recycle()
            captured.first.recycle()
        }
        if (liveMp4 != null) {
            showBanner("Live Photo Saved")
        }
    }

    private suspend fun captureSoftwareNight(imgCap: ImageCapture, state: CameraUiState) {
        val cam = camera
        val originalEv = state.exposureCompensationIndex
        val boostedEv = (originalEv + 2).coerceIn(
            state.capabilities.exposureCompRange.first,
            state.capabilities.exposureCompRange.last
        )
        runCatching { cam?.cameraControl?.setExposureCompensationIndex(boostedEv) }
        delay(180L)

        val frames = mutableListOf<Bitmap>()
        var rotation = 0
        for (i in 1..4) {
            _uiState.update { it.copy(captureProgressLabel = "NIGHT $i/4") }
            val shot = takeSingleBitmap(imgCap)
            if (shot != null) {
                frames.add(shot.first)
                rotation = shot.second
            }
        }
        runCatching { cam?.cameraControl?.setExposureCompensationIndex(originalEv) }

        if (frames.isEmpty()) return
        _uiState.update { it.copy(captureProgressLabel = "STACKING") }
        withContext(Dispatchers.Default) {
            val stacked = NightHdrProcessor.mergeNightFrames(frames)
            frames.forEach { it.recycle() }
            val processed = FilterEngine.processCapturedBitmap(
                source = stacked,
                rotationDegrees = rotation,
                mirrorHorizontal = state.isFrontCamera && state.isMirrorFrontEnabled,
                aspectRatioMode = state.aspectRatioMode,
                filterPreset = state.selectedFilter,
                applyClarity = state.isClarityBoostEnabled
            )
            mediaRepository.savePhoto(processed, null, "NIGHT")
            if (processed !== stacked) processed.recycle()
            stacked.recycle()
        }
        showBanner("Night Multi-Frame Saved")
    }

    private suspend fun captureSoftwareDayHdr(imgCap: ImageCapture, state: CameraUiState) {
        val cam = camera
        val range = state.capabilities.exposureCompRange
        val originalEv = state.exposureCompensationIndex
        val brackets = listOf(
            (originalEv - 2).coerceIn(range.first, range.last),
            originalEv.coerceIn(range.first, range.last),
            (originalEv + 2).coerceIn(range.first, range.last)
        )
        val frames = mutableListOf<Bitmap>()
        var rotation = 0
        brackets.forEachIndexed { idx, ev ->
            _uiState.update { it.copy(captureProgressLabel = "HDR ${idx + 1}/3") }
            runCatching { cam?.cameraControl?.setExposureCompensationIndex(ev) }
            delay(140L)
            val shot = takeSingleBitmap(imgCap)
            if (shot != null) {
                frames.add(shot.first)
                rotation = shot.second
            }
        }
        runCatching { cam?.cameraControl?.setExposureCompensationIndex(originalEv) }

        if (frames.isEmpty()) return
        _uiState.update { it.copy(captureProgressLabel = "FUSING HDR") }
        withContext(Dispatchers.Default) {
            val fused = NightHdrProcessor.fuseHdrFrames(frames)
            frames.forEach { it.recycle() }
            val processed = FilterEngine.processCapturedBitmap(
                source = fused,
                rotationDegrees = rotation,
                mirrorHorizontal = state.isFrontCamera && state.isMirrorFrontEnabled,
                aspectRatioMode = state.aspectRatioMode,
                filterPreset = state.selectedFilter,
                applyClarity = state.isClarityBoostEnabled
            )
            mediaRepository.savePhoto(processed, null, "HDR")
            if (processed !== fused) processed.recycle()
            fused.recycle()
        }
        showBanner("Day HDR Saved")
    }

    private suspend fun takeSingleBitmap(imgCap: ImageCapture): Pair<Bitmap, Int>? {
        return suspendCancellableCoroutine { cont ->
            imgCap.takePicture(
                cameraExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val rot = image.imageInfo.rotationDegrees
                        val bmp = runCatching { image.toBitmap() }.getOrNull()
                        image.close()
                        if (cont.isActive) {
                            cont.resume(if (bmp != null) bmp to rot else null)
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun startVideoRecording() {
        val vidCapture = videoCapture ?: return
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "VID_${timestamp}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/CameraX")
            }
        }
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        var pending = vidCapture.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        if (_uiState.value.isShutterSoundEnabled) {
            runCatching { mediaSound.play(MediaActionSound.START_VIDEO_RECORDING) }
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _uiState.update { it.copy(isRecording = true, isPausedRecording = false, recordingDurationSec = 0L) }
                    startRecordingTimer()
                }
                is VideoRecordEvent.Pause -> {
                    _uiState.update { it.copy(isPausedRecording = true) }
                }
                is VideoRecordEvent.Resume -> {
                    _uiState.update { it.copy(isPausedRecording = false) }
                }
                is VideoRecordEvent.Finalize -> {
                    recordingTimerJob?.cancel()
                    activeRecording = null
                    _uiState.update { it.copy(isRecording = false, isPausedRecording = false, recordingDurationSec = 0L) }
                    if (_uiState.value.isShutterSoundEnabled) {
                        runCatching { mediaSound.play(MediaActionSound.STOP_VIDEO_RECORDING) }
                    }
                    if (!event.hasError()) {
                        showBanner("Video Saved")
                        refreshLatestMedia()
                    } else {
                        showBanner("Recording stopped")
                    }
                }
            }
        }
    }

    fun togglePauseRecording() {
        val rec = activeRecording ?: return
        if (_uiState.value.isPausedRecording) {
            rec.resume()
        } else {
            rec.pause()
        }
    }

    private fun stopVideoRecording() {
        activeRecording?.stop()
    }

    private fun startRecordingTimer() {
        recordingTimerJob?.cancel()
        recordingTimerJob = scope.launch {
            while (true) {
                delay(1000L)
                if (!_uiState.value.isPausedRecording) {
                    _uiState.update { it.copy(recordingDurationSec = it.recordingDurationSec + 1L) }
                }
            }
        }
    }

    fun refreshLatestMedia() {
        scope.launch(Dispatchers.IO) {
            val latest = mediaRepository.loadRecentMedia(1).firstOrNull()
            _uiState.update { it.copy(latestMedia = latest) }
        }
    }

    private fun showBanner(message: String) {
        bannerJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        bannerJob = scope.launch {
            delay(2200L)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    fun release() {
        stopSensors()
        countdownJob?.cancel()
        recordingTimerJob?.cancel()
        activeRecording?.stop()
        livePhotoEngine.clear()
        runCatching { mediaSound.release() }
        cameraExecutor.shutdown()
        scope.cancel()
    }
}
