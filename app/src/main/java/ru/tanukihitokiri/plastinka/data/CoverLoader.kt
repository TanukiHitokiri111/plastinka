package ru.tanukihitokiri.plastinka.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object CoverLoader {
    private val cache = object : LruCache<Long, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: Bitmap) = value.byteCount
    }

    // Call on an IO dispatcher; a missing or inaccessible cover is normal.
    fun load(context: Context, albumId: Long?, path: String?): ImageBitmap? {
        if (albumId != null) cache.get(albumId)?.let { return it.asImageBitmap() }
        val bitmap = try {
            if (Build.VERSION.SDK_INT >= 29) {
                if (albumId == null) null else context.contentResolver.loadThumbnail(
                    ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albums"), albumId),
                    Size(256, 256), null
                )
            } else if (path != null) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(path)
                    retriever.embeddedPicture?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                } finally { retriever.release() }
            } else null
        } catch (_: Exception) { null }
        if (bitmap != null && albumId != null) cache.put(albumId, bitmap)
        return bitmap?.asImageBitmap()
    }
}
