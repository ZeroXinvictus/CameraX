package com.camerax.app.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.model.CameraUiState
import com.camerax.app.model.CaptureMode
import com.camerax.app.model.MediaItem
import com.camerax.app.model.ZoomPreset
import com.camerax.app.ui.theme.CameraPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BottomShutterDeck(
    state: CameraUiState,
    onSelectZoom: (ZoomPreset) -> Unit,
    onSelectMode: (CaptureMode) -> Unit,
    onShutter: () -> Unit,
    onTogglePauseRecording: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenGallery: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CameraPalette.PitchBlack)
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZoomPillSelector(
            activePreset = state.activeZoomPreset,
            currentRatio = state.currentZoomRatio,
            isWideFallback = state.isUsingWideFallback,
            onSelect = onSelectZoom
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (!state.isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CaptureMode.entries.forEach { mode ->
                    val selected = mode == state.captureMode
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) CameraPalette.OpticalAmber else CameraPalette.InkSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 2.dp)
                                .background(if (selected) CameraPalette.OpticalAmber else Color.Transparent)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.isRecording) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CameraPalette.SurfaceElevated)
                        .border(1.dp, CameraPalette.Hairline, CircleShape)
                        .clickable(onClick = onTogglePauseRecording),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isPausedRecording) {
                        PlayTriangleIcon(tint = CameraPalette.OpticalAmber, size = 20.dp)
                    } else {
                        PauseBarsIcon(tint = CameraPalette.InkPrimary, size = 18.dp)
                    }
                }
            } else {
                GalleryThumbButton(
                    latestMedia = state.latestMedia,
                    onClick = onOpenGallery
                )
            }

            ShutterButton(
                isVideoMode = state.captureMode == CaptureMode.VIDEO,
                isRecording = state.isRecording,
                isCapturing = state.isCapturing,
                onClick = onShutter
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(CameraPalette.SurfaceElevated)
                    .border(1.dp, CameraPalette.Hairline, CircleShape)
                    .clickable(enabled = !state.isRecording, onClick = onFlipCamera),
                contentAlignment = Alignment.Center
            ) {
                FlipCameraIcon(
                    tint = if (state.isRecording) CameraPalette.Hairline else CameraPalette.InkPrimary,
                    size = 22.dp
                )
            }
        }
    }
}

@Composable
private fun ZoomPillSelector(
    activePreset: ZoomPreset,
    currentRatio: Float,
    isWideFallback: Boolean,
    onSelect: (ZoomPreset) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC141416))
            .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZoomPreset.entries.forEach { preset ->
            val selected = preset == activePreset
            val labelText = when {
                selected && preset == ZoomPreset.ULTRA_WIDE && isWideFallback -> "0.5W"
                selected -> String.format("%.1fx", currentRatio)
                else -> preset.label
            }
            Box(
                modifier = Modifier
                    .size(width = if (selected) 46.dp else 34.dp, height = 30.dp)
                    .clip(CircleShape)
                    .background(if (selected) CameraPalette.SurfaceElevated else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) CameraPalette.OpticalAmber else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable { onSelect(preset) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelText,
                    color = if (selected) CameraPalette.OpticalAmber else CameraPalette.InkPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .border(3.dp, CameraPalette.InkPrimary, CircleShape)
            .clickable(enabled = !isCapturing, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            isRecording -> {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CameraPalette.RecordRed)
                )
            }
            isVideoMode -> {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(CameraPalette.RecordRed)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing) CameraPalette.OpticalAmber else CameraPalette.InkPrimary)
                )
            }
        }
    }
}

@Composable
private fun GalleryThumbButton(
    latestMedia: MediaItem?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var thumbBitmap by remember(latestMedia?.uri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(latestMedia?.uri) {
        thumbBitmap = if (latestMedia != null) {
            withContext(Dispatchers.IO) {
                loadThumbnail(context.contentResolver, context, latestMedia.uri, latestMedia.isVideo)
            }
        } else {
            null
        }
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CameraPalette.SurfaceElevated)
            .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumbBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Gallery",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "GAL",
                color = CameraPalette.InkSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun loadThumbnail(
    resolver: android.content.ContentResolver,
    context: android.content.Context,
    uri: Uri,
    isVideo: Boolean
): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolver.loadThumbnail(uri, Size(144, 144), null)
        } else if (isVideo) {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0)
            retriever.release()
            frame
        } else {
            resolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream)
            }
        }
    }.getOrNull()
}
