package com.camerax.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.MotionPhotosOff
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.camera.FlashMode
import com.camerax.app.ui.theme.CameraXPalette

@Composable
fun CameraTopBar(
    flash: FlashMode,
    hasFlashUnit: Boolean,
    gridEnabled: Boolean,
    livePhotoEnabled: Boolean,
    recording: Boolean,
    modifier: Modifier = Modifier,
    timerSeconds: Int = 0,
    onFlashClick: () -> Unit,
    onGridClick: () -> Unit,
    onLivePhotoClick: () -> Unit,
    onTimerClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSwitchCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasFlashUnit) {
            TopBarIcon(
                icon = flashIcon(flash),
                contentDescription = "Flash",
                active = flash != FlashMode.OFF,
                onClick = onFlashClick
            )
        }
        Box {
            TopBarIcon(
                icon = Icons.Filled.Timer,
                contentDescription = "Timer",
                active = timerSeconds > 0,
                onClick = onTimerClick
            )
            if (timerSeconds > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(CameraXPalette.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = timerSeconds.toString(),
                        color = Color(0xFF08090B),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        TopBarIcon(
            icon = if (gridEnabled) Icons.Filled.GridOn else Icons.Outlined.GridOn,
            contentDescription = "Grid",
            active = gridEnabled,
            onClick = onGridClick
        )
        TopBarIcon(
            icon = if (livePhotoEnabled) Icons.Filled.MotionPhotosOn else Icons.Outlined.MotionPhotosOff,
            contentDescription = "Live photo",
            active = livePhotoEnabled,
            onClick = onLivePhotoClick
        )
        TopBarIcon(
            icon = Icons.Filled.Settings,
            contentDescription = "Settings",
            active = false,
            onClick = onSettingsClick
        )
        Box(modifier = Modifier.weight(1f))
        if (recording) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(CameraXPalette.Recording)
            )
        }
        ThumbnailButton(onClick = onGalleryClick)
        TopBarIcon(
            icon = Icons.Outlined.FlipCameraAndroid,
            contentDescription = "Switch camera",
            active = false,
            onClick = onSwitchCameraClick
        )
    }
}

@Composable
private fun TopBarIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (active) 1.08f else 1f,
        animationSpec = tween(180),
        label = "topBarIconScale"
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) CameraXPalette.Accent else CameraXPalette.TextPrimary,
            modifier = Modifier
                .size(22.dp)
                .scale(scale)
        )
    }
}

@Composable
private fun ThumbnailButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.PhotoCamera,
            contentDescription = "Gallery",
            tint = CameraXPalette.TextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun flashIcon(flash: FlashMode): ImageVector {
    return when (flash) {
        FlashMode.OFF -> Icons.Filled.FlashOff
        FlashMode.AUTO -> Icons.Filled.FlashAuto
        FlashMode.ON -> Icons.Filled.FlashOn
        FlashMode.TORCH -> Icons.Filled.FlashlightOn
    }
}
