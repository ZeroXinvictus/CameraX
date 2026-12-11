package com.camerax.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.model.CameraUiState
import com.camerax.app.model.CaptureMode
import com.camerax.app.model.FilterPreset
import com.camerax.app.model.FlashMode
import com.camerax.app.model.TimerMode
import com.camerax.app.ui.theme.CameraPalette

@Composable
fun TopControlBar(
    state: CameraUiState,
    onCycleFlash: () -> Unit,
    onToggleLivePhoto: () -> Unit,
    onToggleStabilization: () -> Unit,
    onCycleTimer: () -> Unit,
    onCycleAspectOrQuality: () -> Unit,
    onToggleFilterDrawer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CameraPalette.PitchBlack)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.isRecording) {
            RecordingBadge(
                seconds = state.recordingDurationSec,
                isPaused = state.isPausedRecording,
                qualityLabel = state.videoQualityMode.label
            )
            TopIconButton(
                active = state.flashMode == FlashMode.TORCH,
                onClick = onCycleFlash
            ) { tint ->
                FlashIcon(mode = state.flashMode, tint = tint, size = 18.dp)
            }
            return
        }

        TopIconButton(
            active = state.flashMode == FlashMode.ON || state.flashMode == FlashMode.TORCH,
            onClick = onCycleFlash
        ) { tint ->
            FlashIcon(mode = state.flashMode, tint = tint, size = 18.dp)
        }

        if (state.captureMode == CaptureMode.PHOTO) {
            TopIconButton(
                active = state.isLivePhotoEnabled,
                onClick = onToggleLivePhoto
            ) { tint ->
                LivePhotoIcon(enabled = state.isLivePhotoEnabled, tint = tint, size = 18.dp)
            }
        } else if (state.captureMode == CaptureMode.VIDEO) {
            TopIconButton(
                active = state.isStabilizationEnabled,
                onClick = onToggleStabilization
            ) { tint ->
                StabilizationIcon(enabled = state.isStabilizationEnabled, tint = tint, size = 18.dp)
            }
        } else {
            TopTextPill(
                label = if (state.captureMode == CaptureMode.NIGHT) "NIGHT" else state.captureMode.label,
                active = true,
                onClick = {}
            )
        }

        TopTextPill(
            label = if (state.captureMode == CaptureMode.VIDEO) {
                state.videoQualityMode.label
            } else {
                state.aspectRatioMode.label
            },
            active = false,
            onClick = onCycleAspectOrQuality
        )

        TopTextPill(
            label = if (state.timerMode == TimerMode.OFF) "TMR" else state.timerMode.label,
            active = state.timerMode != TimerMode.OFF,
            onClick = onCycleTimer
        )

        TopIconButton(
            active = state.isFilterDrawerOpen || state.selectedFilter != FilterPreset.NATURAL,
            onClick = onToggleFilterDrawer
        ) { tint ->
            FilterRingsIcon(tint = tint, size = 18.dp)
        }

        TopIconButton(
            active = false,
            onClick = onOpenSettings
        ) { tint ->
            SettingsGearIcon(tint = tint, size = 18.dp)
        }
    }
}

@Composable
private fun RecordingBadge(seconds: Long, isPaused: Boolean, qualityLabel: String) {
    val mins = seconds / 60
    val secs = seconds % 60
    val formatted = String.format("%02d:%02d", mins, secs)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(CameraPalette.SurfaceElevated, RoundedCornerShape(16.dp))
            .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (isPaused) CameraPalette.OpticalAmber else CameraPalette.RecordRed)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatted,
            color = CameraPalette.InkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = qualityLabel,
            color = CameraPalette.InkSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TopIconButton(
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit
) {
    val tint = if (active) CameraPalette.OpticalAmber else CameraPalette.InkPrimary
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (active) Color(0x26F5A623) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content(tint)
    }
}

@Composable
private fun TopTextPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color(0x26F5A623) else CameraPalette.SurfaceElevated)
            .border(
                width = 1.dp,
                color = if (active) CameraPalette.OpticalAmber else CameraPalette.Hairline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) CameraPalette.OpticalAmber else CameraPalette.InkPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
    }
}
