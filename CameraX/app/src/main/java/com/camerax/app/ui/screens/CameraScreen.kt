package com.camerax.app.ui.screens

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.view.ScaleGestureDetector
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.camerax.app.engine.CameraController
import com.camerax.app.model.CaptureMode
import com.camerax.app.model.FilterPreset
import com.camerax.app.ui.components.BottomShutterDeck
import com.camerax.app.ui.components.CompositionGridOverlay
import com.camerax.app.ui.components.FilterStrip
import com.camerax.app.ui.components.FocusPeakingIndicator
import com.camerax.app.ui.components.FocusReticleOverlay
import com.camerax.app.ui.components.HorizonLevelerOverlay
import com.camerax.app.ui.components.LuminanceHistogramWidget
import com.camerax.app.ui.components.ProControlPanel
import com.camerax.app.ui.components.SettingsSheet
import com.camerax.app.ui.components.TopControlBar
import com.camerax.app.ui.theme.CameraPalette

@Composable
fun CameraScreen(controller: CameraController) {
    val state by controller.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        controller.startSensors()
        onDispose {
            controller.stopSensors()
        }
    }

    if (state.isGalleryOpen) {
        GalleryScreen(
            repository = controller.mediaRepository,
            onClose = { controller.setGalleryOpen(false) }
        )
        return
    }

    if (state.isSettingsOpen) {
        SettingsSheet(
            state = state,
            onClose = { controller.setSettingsOpen(false) },
            onSetGrid = controller::setGridMode,
            onSetLeveler = controller::setLevelerEnabled,
            onSetHistogram = controller::setHistogramEnabled,
            onSetFocusPeaking = controller::setFocusPeakingEnabled,
            onSetClarityBoost = controller::setClarityBoostEnabled,
            onSetMirrorFront = controller::setMirrorFrontEnabled,
            onSetShutterSound = controller::setShutterSoundEnabled
        )
        return
    }

    val scaleDetector = remember(context) {
        ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    controller.onPinchZoom(detector.scaleFactor)
                    return true
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraPalette.PitchBlack)
    ) {
        TopControlBar(
            state = state,
            onCycleFlash = controller::cycleFlashMode,
            onToggleLivePhoto = controller::toggleLivePhoto,
            onToggleStabilization = controller::toggleStabilization,
            onCycleTimer = controller::cycleTimerMode,
            onCycleAspectOrQuality = {
                if (state.captureMode == CaptureMode.VIDEO) {
                    controller.cycleVideoQuality()
                } else {
                    controller.cycleAspectRatio()
                }
            },
            onToggleFilterDrawer = controller::toggleFilterDrawer,
            onOpenSettings = { controller.setSettingsOpen(true) }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(CameraPalette.PitchBlack)
        ) {
            val gyroZoomScale = if (state.gyroOffsetX != 0f || state.gyroOffsetY != 0f) 1.08f else 1.0f

            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = gyroZoomScale
                        scaleY = gyroZoomScale
                        translationX = state.gyroOffsetX
                        translationY = state.gyroOffsetY
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset -> controller.tapToFocus(offset, lockFocus = false) },
                            onLongPress = { offset -> controller.tapToFocus(offset, lockFocus = true) }
                        )
                    },
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        setOnTouchListener { _, event ->
                            scaleDetector.onTouchEvent(event)
                            false
                        }
                        controller.bind(lifecycleOwner, this)
                    }
                },
                update = { view ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (state.selectedFilter == FilterPreset.NATURAL) {
                            view.setRenderEffect(null)
                        } else {
                            val cm = ColorMatrix(state.selectedFilter.matrix)
                            val effect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
                            view.setRenderEffect(effect)
                        }
                    }
                }
            )

            CompositionGridOverlay(mode = state.gridMode)

            if (state.isLevelerEnabled) {
                HorizonLevelerOverlay(
                    tiltDegrees = state.tiltDegrees,
                    isLevel = state.isLevel,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            FocusReticleOverlay(reticle = state.focusReticle)

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (state.isHistogramEnabled) {
                    LuminanceHistogramWidget(bins = state.histogramBins)
                }
                if (state.isFocusPeakingEnabled) {
                    FocusPeakingIndicator(score = state.focusPeakingScore)
                }
            }

            val banner = state.captureProgressLabel ?: state.statusBanner
            if (banner != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .background(Color(0xCC111113), RoundedCornerShape(14.dp))
                        .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = banner.uppercase(),
                        color = CameraPalette.OpticalAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    )
                }
            }

            if (state.countdownValue > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x66000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.countdownValue.toString(),
                        color = CameraPalette.InkPrimary,
                        fontSize = 76.sp,
                        fontWeight = FontWeight.Light
                    )
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                if (state.isFilterDrawerOpen) {
                    FilterStrip(
                        selected = state.selectedFilter,
                        onSelect = controller::selectFilter
                    )
                }
                if (state.captureMode == CaptureMode.PRO) {
                    ProControlPanel(
                        state = state,
                        onCycleFocusMode = controller::cycleFocusMode,
                        onSetManualFocus = controller::setManualFocus,
                        onSetEv = controller::setExposureCompensation,
                        onSetIso = controller::setManualIso,
                        onResetAutoIso = controller::resetAutoIso,
                        onSetWhiteBalance = controller::setWhiteBalance
                    )
                }
            }
        }

        BottomShutterDeck(
            state = state,
            onSelectZoom = controller::selectZoomPreset,
            onSelectMode = controller::selectMode,
            onShutter = controller::onShutterPressed,
            onTogglePauseRecording = controller::togglePauseRecording,
            onFlipCamera = controller::toggleCameraFacing,
            onOpenGallery = { controller.setGalleryOpen(true) }
        )
    }
}
