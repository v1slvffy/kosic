package com.kosic.app.backend.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads album artwork from MediaStore with in-memory LRU caches for both
 * decoded bitmaps and derived adaptive ARGB seed colors (computed off the main thread).
 */
object AlbumArtLoader {

    private const val TARGET_PX = 768

    private val cache = object : LruCache<Long, Bitmap>(maxSizeBytes()) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }

    private val seedColorCache = LruCache<Long, Int>(128)

    private fun maxSizeBytes(): Int =
        (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun peek(albumId: Long): Bitmap? = if (albumId <= 0L) null else cache.get(albumId)

    fun peekSeedColorArgb(albumId: Long): Int? =
        if (albumId <= 0L) null else seedColorCache.get(albumId)

    suspend fun load(context: Context, albumId: Long): Bitmap? =
        withContext(Dispatchers.IO) {
            if (albumId <= 0L) return@withContext null
            cache.get(albumId)?.let { existing ->
                if (seedColorCache.get(albumId) == null) {
                    runCatching { ArtworkColorExtractor.extractSeedColorArgb(existing) }
                        .getOrNull()
                        ?.let { seedColorCache.put(albumId, it) }
                }
                return@withContext existing
            }

            val uri: Uri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId
            )
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(input, null, bounds)
                    input.close()

                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, TARGET_PX)
                    }
                    context.contentResolver.openInputStream(uri)?.use { second ->
                        BitmapFactory.decodeStream(second, null, opts)
                    }
                }
            }.getOrNull()

            if (bitmap != null) {
                cache.put(albumId, bitmap)
                runCatching { ArtworkColorExtractor.extractSeedColorArgb(bitmap) }
                    .getOrNull()
                    ?.let { seedColorCache.put(albumId, it) }
            }
            bitmap
        }

    suspend fun loadSeedColorArgb(context: Context, albumId: Long): Int? =
        withContext(Dispatchers.IO) {
            if (albumId <= 0L) return@withContext null
            seedColorCache.get(albumId)?.let { return@withContext it }
            val bmp = load(context, albumId) ?: return@withContext null
            seedColorCache.get(albumId)?.let { return@withContext it }
            val extracted = runCatching { ArtworkColorExtractor.extractSeedColorArgb(bmp) }.getOrNull()
            if (extracted != null) {
                seedColorCache.put(albumId, extracted)
            }
            extracted
        }

    private fun sampleSizeFor(width: Int, height: Int, target: Int): Int {
        if (width <= 0 || height <= 0 || target <= 0) return 1
        var sample = 1
        var largest = maxOf(width, height)
        while (largest / 2 >= target) {
            largest /= 2
            sample *= 2
        }
        return sample
    }
}
