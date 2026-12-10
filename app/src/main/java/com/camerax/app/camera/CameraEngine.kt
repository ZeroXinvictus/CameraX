package com.camerax.app.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.MeteringPoint
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.camerax.app.imaging.FilterEngine
import com.camerax.app.imaging.VideoFilterProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class CameraEngine(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val onEvent: (CameraEvent) -> Unit = {}
) {

    sealed class CameraEvent {
        data class Saved(val uri: Uri, val isVideo: Boolean) : CameraEvent()
        data class Failed(val reason: String) : CameraEvent()
        data class Message(val text: String) : CameraEvent()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cameraExecutor: Executor = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow(CameraUiState())
    val state: StateFlow<CameraUiState> = _state.asStateFlow()

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var preview: Preview? = null
    private var recording: Recording? = null
    private var lensPlan = LensPlan(null, null, null, null, emptyList())
    private var surfaceProvider: Preview.SurfaceProvider? = null
    private var recordingStartedAt = 0L
    private val recordingActive = AtomicBoolean(false)
    private var lastFilterId = "original"
    private var liveRecording: Recording? = null
    private var liveFile: File? = null
    private var timerJob: Job? = null

    private val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    fun attachSurfaceProvider(provider: Preview.SurfaceProvider) {
        surfaceProvider = provider
        preview?.setSurfaceProvider(provider)
    }

    fun start() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val result = runCatching { future.get() }.getOrNull()
            if (result == null) {
                onEvent(CameraEvent.Failed("camera provider unavailable"))
                return@addListener
            }
            provider = result
            lensPlan = LensPlanner.plan(result.availableCameraInfos)
            _state.value = _state.value.copy(
                hasUltraWide = lensPlan.hasUltraWide,
                hasTele = lensPlan.hasTele,
                hasFlashUnit = hasFlash(result),
            )
            bindUseCases()
        }, ContextCompat.getMainExecutor(context))
    }

    fun release() {
        recording?.stop()
        recording = null
        liveRecording?.stop()
        liveRecording = null
        timerJob?.cancel()
        provider?.unbindAll()
        scope.cancel()
    }

    private fun hasFlash(cameraProvider: ProcessCameraProvider): Boolean {
        val infos = cameraProvider.availableCameraInfos
        val mainId = lensPlan.main?.cameraId
        return infos.any { info ->
            val id = runCatching { Camera2CameraInfo.from(info).getCameraId() }.getOrNull()
            if (mainId != null && id != mainId) return@any false
            runCatching {
                Camera2CameraInfo.from(info)
                    .getCameraCharacteristic(CameraCharacteristics.FLASH_INFO_AVAILABLE)
            }.getOrNull() == true
        }
    }

    fun setMode(mode: CameraMode) {
        if (_state.value.mode == mode) return
        if (recordingActive.get()) return
        _state.value = _state.value.copy(mode = mode, errorMessage = null)
        bindUseCases()
    }

    fun setFlash(flash: FlashMode) {
        _state.value = _state.value.copy(flash = flash)
        imageCapture?.flashMode = when (flash) {
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
        }
        camera?.cameraControl?.enableTorch(flash == FlashMode.TORCH)
    }

    fun setLens(lens: Lens) {
        if (_state.value.lens == lens) return
        when (lens) {
            Lens.ULTRA_WIDE -> {
                val target = lensPlan.ultraWide
                if (target != null) {
                    _state.value = _state.value.copy(
                        lens = lens,
                        emulatedUltraWide = false,
                        zoomRatio = 1f,
                        zoomDisplay = 0.5f,
                        zoomLabel = "0.5",
                    )
                    bindUseCases(forceSelector = target.selector)
                } else {
                    _state.value = _state.value.copy(
                        lens = lens,
                        emulatedUltraWide = true,
                        zoomRatio = 1f,
                        zoomDisplay = 0.5f,
                        zoomLabel = "0.5",
                    )
                }
            }
            Lens.TELE -> {
                val target = lensPlan.tele
                if (target != null) {
                    _state.value = _state.value.copy(
                        lens = lens,
                        emulatedUltraWide = false,
                        zoomRatio = 1f,
                        zoomDisplay = 2f,
                        zoomLabel = "2.0",
                    )
                    bindUseCases(forceSelector = target.selector)
                } else {
                    _state.value = _state.value.copy(
                        lens = Lens.WIDE,
                        emulatedUltraWide = false,
                        zoomDisplay = 2f,
                        zoomLabel = "2.0",
                    )
                    setZoomRatio(2f)
                }
            }
            Lens.WIDE -> {
                val target = lensPlan.main
                _state.value = _state.value.copy(
                    lens = lens,
                    emulatedUltraWide = false,
                    zoomRatio = 1f,
                    zoomDisplay = 1f,
                    zoomLabel = "1.0",
                )
                bindUseCases(forceSelector = target?.selector)
            }
        }
    }

    fun applyZoomPreset(ratio: Float) {
        when {
            ratio <= 0.6f -> setLens(Lens.ULTRA_WIDE)
            ratio >= 1.9f -> setLens(Lens.TELE)
            else -> setLens(Lens.WIDE)
        }
    }

    fun setZoomRatio(ratio: Float) {
        val zoomState = camera?.cameraInfo?.zoomState?.value
        val min = zoomState?.minZoomRatio ?: 1f
        val max = zoomState?.maxZoomRatio ?: 10f
        val effective = ratio.coerceIn(min, max)
        camera?.cameraControl?.setZoomRatio(effective)
        _state.value = _state.value.copy(
            zoomRatio = effective,
            zoomDisplay = effective,
            zoomLabel = zoomLabel(effective),
            emulatedUltraWide = false,
        )
    }

    fun focusAt(meteringPoint: MeteringPoint) {
        val action = FocusMeteringAction.Builder(meteringPoint)
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()
        camera?.cameraControl?.startFocusAndMetering(action)
    }

    fun setFocusMode(mode: FocusMode) {
        _state.value = _state.value.copy(focusMode = mode)
        bindUseCases()
    }

    fun setProSettings(settings: ProSettings) {
        _state.value = _state.value.copy(pro = settings)
        bindUseCases()
    }

    fun setFilter(filterId: String) {
        lastFilterId = filterId
        _state.value = _state.value.copy(filterId = filterId)
    }

    fun setLivePhotoEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(livePhotoEnabled = enabled)
    }

    fun setGridEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(gridEnabled = enabled)
    }

    fun setTimerSeconds(seconds: Int) {
        _state.value = _state.value.copy(timerSeconds = seconds)
    }

    fun switchCamera() {
        if (lensPlan.front == null) return
        if (recordingActive.get()) return
        _state.value = _state.value.copy(frontCamera = !_state.value.frontCamera)
        bindUseCases()
    }
    private fun buildImageCapture(): ImageCapture {
        val state = _state.value
        val builder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(100)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(4000, 3000),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        )
                    )
                    .build()
            )
            .setFlashMode(
                when (state.flash) {
                    FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
                    FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                    FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                    FlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
                }
            )
        applyInterop(builder)
        return builder.build()
    }

    private fun applyInterop(builder: ImageCapture.Builder) {
        val state = _state.value
        val extender = Camera2Interop.Extender(builder)
        when (state.mode) {
            CameraMode.NIGHT -> {
                extender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_OFF,
                )
                extender.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, 100_000_000L)
                extender.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, 3200)
            }
            CameraMode.PRO -> {
                val pro = state.pro
                extender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_OFF,
                )
                extender.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, pro.iso ?: 400)
                extender.setCaptureRequestOption(
                    CaptureRequest.SENSOR_EXPOSURE_TIME,
                    pro.shutterNanos ?: 20_000_000L,
                )
                applyWhiteBalance(extender, pro.whiteBalance)
                pro.focusDistance?.let { distance ->
                    extender.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_OFF,
                    )
                    extender.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, distance)
                }
            }
            else -> Unit
        }
        when (state.focusMode) {
            FocusMode.MACRO -> extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CameraMetadata.CONTROL_AF_MODE_MACRO,
            )
            FocusMode.MANUAL -> {
                extender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_OFF,
                )
            }
            FocusMode.AUTO -> Unit
        }
    }

    private fun applyWhiteBalance(extender: Camera2Interop.Extender<ImageCapture>, mode: WhiteBalance) {
        when (mode) {
            WhiteBalance.AUTO -> extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CameraMetadata.CONTROL_AWB_MODE_AUTO,
            )
            WhiteBalance.DAYLIGHT -> extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT,
            )
            WhiteBalance.CLOUDY -> extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
            )
            WhiteBalance.TUNGSTEN -> extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT,
            )
            WhiteBalance.FLUORESCENT -> extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT,
            )
        }
    }

    private fun buildVideoCapture(): VideoCapture<Recorder> {
        val qualitySelector = QualitySelector.fromOrderedList(
            listOf(Quality.UHD, Quality.FHD, Quality.HD),
            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
        )
        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .setExecutor(cameraExecutor)
            .build()
        val builder = VideoCapture.Builder(recorder)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        )
                    )
                    .build()
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setVideoStabilizationEnabled(true)
        }
        return builder.build()
    }

    private fun buildPreview(): Preview {
        val builder = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        )
                    )
                    .build()
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setPreviewStabilizationEnabled(true)
        }
        val built = builder.build()
        surfaceProvider?.let { built.setSurfaceProvider(it) }
        return built
    }

    private fun bindUseCases(forceSelector: CameraSelector? = null) {
        val cameraProvider = provider ?: return
        val selector = forceSelector ?: currentSelector()
        val previewUseCase = buildPreview()
        val captureUseCase = buildImageCapture()
        val videoUseCase = buildVideoCapture()
        preview = previewUseCase
        imageCapture = captureUseCase
        videoCapture = videoUseCase
        cameraProvider.unbindAll()
        var bound = runCatching {
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                selector,
                previewUseCase,
                captureUseCase,
                videoUseCase,
            )
        }.getOrNull()
        if (bound == null) {
            bound = runCatching {
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, captureUseCase)
            }.getOrNull()
            videoCapture = null
        }
        if (bound == null) {
            _state.value = _state.value.copy(cameraReady = false, errorMessage = "camera unavailable")
            onEvent(CameraEvent.Failed("camera unavailable"))
            return
        }
        camera = bound
        _state.value = _state.value.copy(cameraReady = true, errorMessage = null)
        observeZoom(bound)
    }

    private fun currentSelector(): CameraSelector {
        val plan = lensPlan
        val option = if (_state.value.frontCamera) {
            plan.front
        } else {
            when (_state.value.lens) {
                Lens.ULTRA_WIDE -> plan.ultraWide ?: plan.main
                Lens.TELE -> plan.tele ?: plan.main
                Lens.WIDE -> plan.main
            }
        }
        return option?.selector ?: CameraSelector.DEFAULT_BACK_CAMERA
    }

    private fun observeZoom(bound: Camera) {
        bound.cameraInfo.zoomState.observe(lifecycleOwner) { zoom ->
            val ratio = zoom.zoomRatio
            val min = zoom.minZoomRatio
            if (ratio < 1f && min < 1f && abs(ratio - _state.value.zoomRatio) > 0.01f) {
                _state.value = _state.value.copy(zoomRatio = ratio, zoomLabel = zoomLabel(ratio))
            }
        }
    }

    private fun zoomLabel(ratio: Float): String {
        return when {
            abs(ratio - 0.5f) < 0.06f -> "0.5"
            abs(ratio - 1f) < 0.06f -> "1.0"
            abs(ratio - 2f) < 0.08f -> "2.0"
            else -> String.format(Locale.US, "%.1f", ratio)
        }
    }

    fun capturePhoto() {
        if (_state.value.capturing) return
        if (_state.value.mode == CameraMode.VIDEO) {
            if (_state.value.recording) stopRecording() else startRecording()
            return
        }
        val delaySeconds = _state.value.timerSeconds
        if (delaySeconds > 0) {
            scope.launch {
                for (remaining in delaySeconds downTo 1) {
                    _state.value = _state.value.copy(countdown = remaining)
                    delay(1000)
                }
                _state.value = _state.value.copy(countdown = 0)
                performCapture()
            }
            return
        }
        performCapture()
    }

    private fun performCapture() {
        val wantsLive = _state.value.livePhotoEnabled && _state.value.mode == CameraMode.PHOTO
        if (wantsLive) {
            startLiveSegment()
            scope.launch {
                delay(280)
                takeStill(wantsLive)
            }
            return
        }
        takeStill(false)
    }

    private fun takeStill(wantsLive: Boolean) {
        val capture = imageCapture ?: return
        if (_state.value.capturing) return
        if (wantsLive) stillRequestAt = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(capturing = true)
        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    image.close()
                    scope.launch {
                        finishPhoto(bytes, wantsLive)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    _state.value = _state.value.copy(capturing = false)
                    if (wantsLive) stopLiveSegment()
                    onEvent(CameraEvent.Failed(exception.message ?: "capture failed"))
                }
            },
        )
    }

    private suspend fun finishPhoto(rawJpeg: ByteArray, wantsLive: Boolean) {
        val state = _state.value
        val filterId = lastFilterId
        val needsFov = state.emulatedUltraWide
        val processed = withContext(Dispatchers.IO) {
            var bytes = rawJpeg
            if (needsFov) bytes = expandFieldOfView(bytes)
            if (filterId != "original") bytes = FilterEngine.applyToJpeg(bytes, filterId, 97)
            bytes
        }
        val base = "CAMX_${stamp.format(Date())}"
        if (wantsLive) {
            delay(700)
            val clip = awaitLiveSegment()
            if (clip != null && clip.size > 1024) {
                val offsetMicros = if (stillRequestAt > liveSegmentStartedAt) {
                    (stillRequestAt - liveSegmentStartedAt) * 1000L
                } else {
                    0L
                }
                val motion = withContext(Dispatchers.IO) {
                    MotionPhotoWriter.build(processed, clip, offsetMicros)
                }
                val uri = withContext(Dispatchers.IO) {
                    MediaStoreSaver.saveImage(context, motion, "$base.jpg")
                }
                _state.value = _state.value.copy(capturing = false, lastSavedUri = uri?.toString())
                if (uri != null) {
                    onEvent(CameraEvent.Saved(uri, false))
                } else {
                    onEvent(CameraEvent.Failed("unable to save motion photo"))
                }
                return
            }
        }
        val uri = withContext(Dispatchers.IO) {
            MediaStoreSaver.saveImage(context, processed, "$base.jpg")
        }
        _state.value = _state.value.copy(capturing = false, lastSavedUri = uri?.toString())
        if (uri != null) {
            onEvent(CameraEvent.Saved(uri, false))
        } else {
            onEvent(CameraEvent.Failed("unable to save photo"))
        }
    }

    private fun expandFieldOfView(jpeg: ByteArray): ByteArray {
        return runCatching {
            val source = android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
                ?: return jpeg
            val expanded = FilterEngine.applyFovExpansion(source, 1.4f)
            val stream = java.io.ByteArrayOutputStream()
            expanded.compress(android.graphics.Bitmap.CompressFormat.JPEG, 97, stream)
            if (expanded !== source) expanded.recycle()
            source.recycle()
            stream.toByteArray()
        }.getOrDefault(jpeg)
    }

    private var liveSegment: Recording? = null
    private var liveBytes: Deferred<ByteArray?>? = null
    private var liveSegmentStartedAt = 0L
    private var stillRequestAt = 0L

    private fun startLiveSegment() {
        val capture = videoCapture ?: return
        val file = File(context.cacheDir, "live_${SystemClock.elapsedRealtime()}.mp4")
        val deferred = CompletableDeferred<ByteArray?>()
        liveBytes = deferred
        liveSegmentStartedAt = SystemClock.elapsedRealtime()
        stillRequestAt = 0L
        val pending = capture.output.prepareRecording(context, FileOutputOptions.Builder(file).build())
        liveSegment = pending.start(cameraExecutor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                val bytes = if (event.hasError()) {
                    null
                } else {
                    runCatching { file.readBytes() }.getOrNull()
                }
                deferred.complete(bytes)
                runCatching { file.delete() }
            }
        }
    }

    private fun stopLiveSegment() {
        liveSegment?.stop()
        liveSegment = null
    }

    private suspend fun awaitLiveSegment(): ByteArray? {
        val deferred = liveBytes ?: return null
        liveBytes = null
        stopLiveSegment()
        return withTimeoutOrNull(4000L) { deferred.await() }
    }

    fun startRecording() {
        val capture = videoCapture
        if (capture == null) {
            onEvent(CameraEvent.Failed("video capture unavailable"))
            return
        }
        if (recordingActive.get()) return
        val file = File(context.cacheDir, "vid_${SystemClock.elapsedRealtime()}.mp4")
        val pending = capture.output.prepareRecording(context, FileOutputOptions.Builder(file).build())
        recordingStartedAt = SystemClock.elapsedRealtime()
        recordingActive.set(true)
        _state.value = _state.value.copy(recording = true, recordingMillis = 0L)
        recording = pending.start(cameraExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    startTimer()
                }
                is VideoRecordEvent.Finalize -> {
                    recordingActive.set(false)
                    timerJob?.cancel()
                    timerJob = null
                    recording = null
                    _state.value = _state.value.copy(recording = false, recordingMillis = 0L)
                    if (event.hasError()) {
                        runCatching { file.delete() }
                        onEvent(CameraEvent.Failed("recording failed: ${event.error}"))
                    } else {
                        publishVideo(file)
                    }
                }
                else -> Unit
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (recordingActive.get()) {
                delay(200)
                val elapsed = SystemClock.elapsedRealtime() - recordingStartedAt
                _state.value = _state.value.copy(recordingMillis = elapsed)
            }
        }
    }

    fun stopRecording() {
        recording?.stop()
    }

    private fun publishVideo(file: File) {
        scope.launch {
            val filterId = lastFilterId
            val needsFilter = filterId != "original" && VideoFilterProcessor.supportsFilter(filterId)
            val finalFile = if (needsFilter) {
                val target = File(context.cacheDir, "filt_${file.name}")
                val ok = withContext(Dispatchers.IO) {
                    var result: File? = null
                    val latch = kotlinx.coroutines.CompletableDeferred<File?>()
                    VideoFilterProcessor.process(
                        context,
                        Uri.fromFile(file),
                        filterId,
                        target,
                        { output -> latch.complete(output) },
                        { latch.complete(null) },
                    )
                    result = latch.await()
                    result
                }
                if (ok != null) {
                    ok
                } else {
                    file
                }
            } else {
                file
            }
            val name = "CAMX_${stamp.format(Date())}.mp4"
            val uri = withContext(Dispatchers.IO) {
                MediaStoreSaver.saveVideo(context, finalFile, name)
            }
            runCatching { finalFile.delete() }
            runCatching { if (finalFile !== file) file.delete() }
            if (uri != null) {
                onEvent(CameraEvent.Saved(uri, true))
            } else {
                onEvent(CameraEvent.Failed("unable to save video"))
            }
        }
    }
}
