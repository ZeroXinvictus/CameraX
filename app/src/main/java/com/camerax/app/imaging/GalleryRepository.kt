package com.camerax.app.imaging

import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class GalleryItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val dateMillis: Long,
    val displayName: String
)

object GalleryRepository {

    private const val ALBUM = "CameraX"

    fun recentImages(context: Context, limit: Int = 40): List<GalleryItem> {
        return query(
            context,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media._ID,
            limit,
            false,
        )
    }

    fun recentVideos(context: Context, limit: Int = 40): List<GalleryItem> {
        return query(
            context,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media._ID,
            limit,
            true,
        )
    }

    fun latestThumbnailUri(context: Context): Uri? {
        val images = recentImages(context, 1)
        if (images.isNotEmpty()) return images.first().uri
        val videos = recentVideos(context, 1)
        return videos.firstOrNull()?.uri
    }

    private fun query(
        context: Context,
        collection: Uri,
        nameColumn: String,
        dateColumn: String,
        idColumn: String,
        limit: Int,
        isVideo: Boolean
    ): List<GalleryItem> {
        val resolver = context.contentResolver
        val items = mutableListOf<GalleryItem>()
        val projections = arrayOf(idColumn, nameColumn, dateColumn)
        runCatching {
            val bucketSelection = "$nameColumn LIKE ?"
            val bucketArgs = arrayOf("%$ALBUM%")
            resolver.query(collection, projections, bucketSelection, bucketArgs, "$dateColumn DESC")
                ?.use { cursor ->
                    val idIndex = cursor.getColumnIndex(idColumn)
                    val nameIndex = cursor.getColumnIndex(nameColumn)
                    val dateIndex = cursor.getColumnIndex(dateColumn)
                    while (cursor.moveToNext() && items.size < limit) {
                        val id = if (idIndex >= 0) cursor.getLong(idIndex) else 0L
                        val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
                        val date = if (dateIndex >= 0) cursor.getLong(dateIndex) else 0L
                        val uri = Uri.withAppendedPath(collection, id.toString())
                        items.add(GalleryItem(id, uri, isVideo, date * 1000L, name))
                    }
                }
        }
        if (items.isEmpty()) {
            runCatching {
                resolver.query(collection, projections, null, null, "$dateColumn DESC")
                    ?.use { cursor ->
                        val idIndex = cursor.getColumnIndex(idColumn)
                        val nameIndex = cursor.getColumnIndex(nameColumn)
                        val dateIndex = cursor.getColumnIndex(dateColumn)
                        while (cursor.moveToNext() && items.size < limit) {
                            val id = if (idIndex >= 0) cursor.getLong(idIndex) else 0L
                            val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
                            val date = if (dateIndex >= 0) cursor.getLong(dateIndex) else 0L
                            val uri = Uri.withAppendedPath(collection, id.toString())
                            items.add(GalleryItem(id, uri, isVideo, date * 1000L, name))
                        }
                    }
            }
        }
        return items
    }
}