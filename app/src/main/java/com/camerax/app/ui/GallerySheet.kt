package com.camerax.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.imaging.GalleryItem
import com.camerax.app.imaging.GalleryRepository
import com.camerax.app.ui.theme.CameraXPalette

@Composable
fun GallerySheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<GalleryItem>>(emptyList()) }

    LaunchedEffect(visible) {
        items = GalleryRepository.recentImages(context, 30) + GalleryRepository.recentVideos(context, 30)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CameraXPalette.Scrim)
            .clickable(onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(CameraXPalette.Panel)
                .padding(vertical = 18.dp)
                .clickable(enabled = false) {}
        ) {
            Text(
                text = "CAPTURES",
                color = CameraXPalette.TextSecondary,
                fontSize = 11.sp,
                letterSpacing = 2.2.sp,
                modifier = Modifier.padding(start = 18.dp, bottom = 12.dp)
            )
            if (items.isEmpty()) {
                Text(
                    text = "No captures yet",
                    color = CameraXPalette.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp)
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items) { item ->
                        GalleryThumbnail(context = context, item = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryThumbnail(context: Context, item: GalleryItem) {
    val bitmap by remember(item.uri.toString()) {
        mutableStateOf(loadThumbnail(context, item))
    }
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CameraXPalette.Chrome)
    ) {
        bitmap?.let { loaded ->
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (item.isVideo) {
            Text(
                text = "VIDEO",
                color = CameraXPalette.Accent,
                fontSize = 8.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            )
        }
    }
}

private fun loadThumbnail(context: Context, item: GalleryItem): android.graphics.Bitmap? {
    return runCatching {
        if (item.isVideo) {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, item.uri)
                retriever.frameAtTime
            } finally {
                retriever.release()
            }
        } else {
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    }.getOrNull()
}
