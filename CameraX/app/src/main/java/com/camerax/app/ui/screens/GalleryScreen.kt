package com.camerax.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.camerax.app.engine.LivePhotoEngine
import com.camerax.app.engine.MediaStoreRepository
import com.camerax.app.model.MediaItem
import com.camerax.app.ui.components.BackArrowIcon
import com.camerax.app.ui.components.LivePhotoIcon
import com.camerax.app.ui.components.ShareIcon
import com.camerax.app.ui.components.TrashIcon
import com.camerax.app.ui.theme.CameraPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun GalleryScreen(
    repository: MediaStoreRepository,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var activeBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPlayingLive by remember { mutableStateOf(false) }
    var extractedLiveFile by remember { mutableStateOf<File?>(null) }
    var exifMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showExif by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        items = withContext(Dispatchers.IO) { repository.loadRecentMedia(60) }
    }

    val currentItem = items.getOrNull(selectedIndex)

    LaunchedEffect(currentItem?.uri) {
        isPlayingLive = false
        extractedLiveFile?.delete()
        extractedLiveFile = null
        exifMap = emptyMap()
        if (currentItem != null && !currentItem.isVideo) {
            activeBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(currentItem.uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
            exifMap = withContext(Dispatchers.IO) { repository.readExifSummary(currentItem.uri) }
            if (currentItem.isLivePhoto) {
                extractedLiveFile = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(currentItem.uri)?.readBytes()
                        if (bytes != null) LivePhotoEngine.extractEmbeddedMp4(context, bytes) else null
                    }.getOrNull()
                }
            }
        } else {
            activeBitmap = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            extractedLiveFile?.delete()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraPalette.PitchBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CameraPalette.SurfaceElevated)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                BackArrowIcon(tint = CameraPalette.InkPrimary, size = 20.dp)
            }

            if (currentItem != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentItem.isLivePhoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x26F5A623))
                                .border(1.dp, CameraPalette.OpticalAmber, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (extractedLiveFile != null) {
                                        isPlayingLive = !isPlayingLive
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            LivePhotoIcon(enabled = true, tint = CameraPalette.OpticalAmber, size = 14.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isPlayingLive) "STOP" else "LIVE",
                                color = CameraPalette.OpticalAmber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showExif) CameraPalette.OpticalAmber else CameraPalette.SurfaceElevated)
                            .clickable { showExif = !showExif }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "EXIF",
                            color = if (showExif) CameraPalette.PitchBlack else CameraPalette.InkPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CameraPalette.SurfaceElevated)
                            .clickable {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = if (currentItem.isVideo) "video/mp4" else "image/jpeg"
                                    putExtra(Intent.EXTRA_STREAM, currentItem.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Media"))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        ShareIcon(tint = CameraPalette.InkPrimary, size = 18.dp)
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CameraPalette.SurfaceElevated)
                            .clickable {
                                scope.launch {
                                    val deleted = withContext(Dispatchers.IO) { repository.deleteItem(currentItem) }
                                    if (deleted) {
                                        val updated = items.toMutableList().apply { removeAt(selectedIndex) }
                                        items = updated
                                        selectedIndex = selectedIndex.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        TrashIcon(tint = CameraPalette.RecordRed, size = 18.dp)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CameraPalette.PitchBlack),
            contentAlignment = Alignment.Center
        ) {
            when {
                currentItem == null -> {
                    Text(
                        text = "NO MEDIA CAPTURED YET",
                        color = CameraPalette.InkSecondary,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                }
                currentItem.isVideo -> {
                    VideoPlayerBox(uri = currentItem.uri)
                }
                isPlayingLive && extractedLiveFile != null -> {
                    VideoPlayerBox(uri = Uri.fromFile(extractedLiveFile))
                }
                activeBitmap != null -> {
                    Image(
                        bitmap = activeBitmap!!.asImageBitmap(),
                        contentDescription = currentItem.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentItem.uri, extractedLiveFile) {
                                detectTapGestures(
                                    onLongPress = {
                                        if (extractedLiveFile != null) {
                                            isPlayingLive = true
                                        }
                                    },
                                    onTap = {
                                        if (isPlayingLive) isPlayingLive = false
                                    }
                                )
                            }
                    )
                }
            }

            if (currentItem?.isLivePhoto == true && !isPlayingLive && extractedLiveFile != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .background(Color(0xB3000000), RoundedCornerShape(14.dp))
                        .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "HOLD PHOTO OR TAP LIVE TO PLAY MOTION",
                        color = CameraPalette.InkPrimary,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            if (showExif && currentItem != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xDD111113))
                        .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = currentItem.displayName,
                        color = CameraPalette.OpticalAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (currentItem.width > 0 && currentItem.height > 0) {
                        Text(
                            text = "Dimensions: ${currentItem.width} x ${currentItem.height}",
                            color = CameraPalette.InkPrimary,
                            fontSize = 11.sp
                        )
                    }
                    exifMap.forEach { (k, v) ->
                        Text(
                            text = "$k: $v",
                            color = CameraPalette.InkSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CameraPalette.SurfaceDark)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items) { index, item ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 46.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CameraPalette.SurfaceElevated)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) CameraPalette.OpticalAmber else CameraPalette.Hairline,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { selectedIndex = index },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                item.isVideo -> "VID"
                                item.isLivePhoto -> "LIVE"
                                else -> "IMG"
                            },
                            color = if (selected) CameraPalette.OpticalAmber else CameraPalette.InkSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerBox(uri: Uri) {
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .height(320.dp),
        factory = { ctx ->
            VideoView(ctx).apply {
                setVideoURI(uri)
                setOnPreparedListener { mp ->
                    mp.isLooping = true
                    start()
                }
            }
        },
        update = { view ->
            view.setVideoURI(uri)
            view.start()
        }
    )
}
