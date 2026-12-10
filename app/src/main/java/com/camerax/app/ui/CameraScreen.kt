package com.camerax.app.ui

import androidx.camera.core.MeteringPointFactory
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.camerax.app.camera.CameraEngine
import com.camerax.app.camera.CameraMode
import com.camerax.app.camera.FlashMode
import com.camerax.app.ui.components.CameraChrome
import com.camerax.app.ui.components.CameraTopBar
import com.camerax.app.ui.components.ControlSheet
import com.camerax.app.ui.components.FocusIndicator
import com.camerax.app.ui.components.FilterStrip
import com.camerax.app.ui.components.ModeSelector
import com.camerax.app.ui.components.ShutterButton
import com.camerax.app.ui.components.ZoomSelector
import com.camerax.app.ui.theme.CameraXPalette

@Composable
fun CameraScreen(
    engine: CameraEngine,
    modifier: Modifier = Modifier,
    previewSlot: @Composable () -> Unit = {},
    meteringPointFactory: MeteringPointFactory? = null,
    onGalleryClick: () -> Unit = {},
    onFocusRequest: ((x: Float, y: Float) -> Unit)? = null
) {
    val state by engine.state.collectAsStateWithLifecycle()
    var focusIndicator by remember { mutableStateOf<FocusIndicator?>(null) }
    var sheetVisible by remember { mutableStateOf(false) }
    var galleryVisible by remember { mutableStateOf(false) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var timerSeconds by remember { mutableStateOf(0) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var focusStamp by remember { mutableStateOf(0L) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CameraXPalette.Chrome)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.statusBarsPadding()) {
                CameraTopBar(
                    flash = state.flash,
                    hasFlashUnit = state.hasFlashUnit,
                    gridEnabled = state.gridEnabled,
                    livePhotoEnabled = state.livePhotoEnabled,
                    recording = state.recording,
                    timerSeconds = state.timerSeconds,
                    onFlashClick = {
                        val next = when (state.flash) {
                            FlashMode.OFF -> FlashMode.AUTO
                            FlashMode.AUTO -> FlashMode.ON
                            FlashMode.ON -> FlashMode.TORCH
                            FlashMode.TORCH -> FlashMode.OFF
                        }
                        engine.setFlash(next)
                    },
                    onGridClick = { engine.setGridEnabled(!state.gridEnabled) },
                    onLivePhotoClick = { engine.setLivePhotoEnabled(!state.livePhotoEnabled) },
                    onTimerClick = {
                        timerSeconds = when (timerSeconds) {
                            0 -> 3
                            3 -> 10
                            else -> 0
                        }
                    },
                    onSettingsClick = { sheetVisible = true },
                    onSwitchCameraClick = { engine.switchCamera() },
                    onGalleryClick = { galleryVisible = true }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { previewSize = it }
                    .pointerInput(previewSize) {
                        detectTapGestures { offset ->
                            focusStamp += 1L
                            focusIndicator = FocusIndicator(offset.x, offset.y, focusStamp)
                            onFocusRequest?.invoke(offset.x, offset.y)
                            val meteringPoint = meteringPointFactory?.createPoint(offset.x, offset.y)
                            if (meteringPoint != null) {
                                engine.focusAt(meteringPoint)
                            }
                        }
                    }
            ) {
                CameraChrome(
                    gridEnabled = state.gridEnabled,
                    focusIndicator = focusIndicator,
                    modifier = Modifier.fillMaxSize()
                ) {
                    previewSlot()
                }
            }

            ModeSelector(
                selectedMode = state.mode,
                onModeSelected = { engine.setMode(it) },
                modifier = Modifier.fillMaxWidth()
            )

            val filterHeight by animateDpAsState(
                targetValue = if (filtersExpanded) 76.dp else 0.dp,
                animationSpec = tween(240),
                label = "filterStripHeight"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(filterHeight)
            ) {
                FilterStrip(
                    selectedFilterId = state.filterId,
                    onFilterSelected = { engine.setFilter(it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            BottomControlRow(
                zoomRatio = state.zoomDisplay,
                mode = state.mode,
                recording = state.recording,
                recordingMillis = state.recordingMillis,
                countdown = state.countdown,
                capturing = state.capturing,
                onZoomChange = { engine.applyZoomPreset(it) },
                onShutterClick = { engine.capturePhoto() },
                onGalleryClick = { galleryVisible = true },
                onFilterClick = { filtersExpanded = !filtersExpanded },
                filtersExpanded = filtersExpanded
            )
        }

        GallerySheet(
            visible = galleryVisible,
            onDismiss = { galleryVisible = false }
        )

        state.errorMessage?.let { message ->
            ErrorBanner(
                message = message,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            )
        }

        ControlSheet(
            visible = sheetVisible,
            state = state,
            onFocusModeChange = { engine.setFocusMode(it) },
            onWhiteBalanceChange = { wb ->
                engine.setProSettings(state.pro.copy(whiteBalance = wb))
            },
            onProSettingsChange = { engine.setProSettings(it) },
            onLensChange = { engine.setLens(it) },
            onDismiss = { sheetVisible = false },
        )
    }
}

@Composable
private fun BottomControlRow(
    zoomRatio: Float,
    mode: CameraMode,
    recording: Boolean,
    recordingMillis: Long,
    countdown: Int,
    capturing: Boolean,
    onZoomChange: (Float) -> Unit,
    onShutterClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onFilterClick: () -> Unit,
    filtersExpanded: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .navigationBarsPadding()
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        ZoomSelector(
            zoomRatio = zoomRatio,
            onZoomChange = onZoomChange,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 2.dp)
        )

        ShutterButton(
            mode = mode,
            recording = recording,
            enabled = !capturing,
            recordingMillis = recordingMillis,
            countdown = countdown,
            onClick = onShutterClick,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(x = (-74).dp)
                .padding(bottom = 8.dp)
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                .clickable(onClick = onGalleryClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = "Gallery",
                tint = CameraXPalette.TextSecondary,
                modifier = Modifier.size(19.dp)
            )
        }

        val filterScale by animateFloatAsState(
            targetValue = if (filtersExpanded) 1.1f else 1f,
            animationSpec = tween(200),
            label = "filterButtonScale"
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 12.dp)
                .size(42.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(
                    if (filtersExpanded) CameraXPalette.Accent.copy(alpha = 0.2f) else CameraXPalette.Pill
                )
                .clickable(onClick = onFilterClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = "Filters",
                tint = if (filtersExpanded) CameraXPalette.Accent else CameraXPalette.TextPrimary,
                modifier = Modifier
                    .size(21.dp)
                    .scale(filterScale)
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = message,
        color = CameraXPalette.TextPrimary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CameraXPalette.Panel)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    )
}
