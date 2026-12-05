package com.carmedia.player.data.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.disk.DiskCache
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.pxOrElse
import com.carmedia.player.core.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Collections

/** Image request model for a media item's thumbnail (video frame or embedded album art). */
data class MediaThumb(val uri: String, val type: MediaType, val version: Long = 0)

/**
 * P02-05: extracts a thumbnail once, downsampled to the requested size (max [MAX_PX]),
 * stores it as JPEG in Coil's disk LRU (256 MB) and serves it from there afterwards.
 * At most [PARALLEL] extractions run at once so scrolling a grid never decodes many videos.
 */
class ThumbnailFetcher(
    private val context: Context,
    private val data: MediaThumb,
    private val options: Options,
    private val diskCache: DiskCache?,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val key = "thumb:${data.uri}:${data.version}"
        if (key in noArt) throw IOException("No artwork")
        diskCache?.openSnapshot(key)?.let { snap ->
            return SourceResult(ImageSource(snap.data, diskCache.fileSystem, key, snap), "image/jpeg", DataSource.DISK)
        }
        val target = options.size.width.pxOrElse { MAX_PX }.coerceIn(64, MAX_PX)
        val bitmap = permits.withPermit { withContext(Dispatchers.IO) { extract(target) } }
        if (bitmap == null) {
            noArt += key
            throw IOException("No artwork for ${data.uri}")
        }
        val cache = diskCache
        val editor = cache?.openEditor(key)
        if (cache != null && editor != null) {
            try {
                cache.fileSystem.write(editor.data) { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream()) }
                editor.commitAndOpenSnapshot()?.let { snap ->
                    return SourceResult(ImageSource(snap.data, cache.fileSystem, key, snap), "image/jpeg", DataSource.DISK)
                }
            } catch (e: Exception) {
                runCatching { editor.abort() }
            }
        }
        // No disk cache: hand the bitmap back as an in-memory JPEG.
        val bytes = java.io.ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        return SourceResult(
            ImageSource(okio.Buffer().write(bytes), context),
            "image/jpeg",
            DataSource.DISK,
        )
    }

    private fun extract(target: Int): Bitmap? {
        val r = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(data.uri)
            if (uri.scheme == "file") r.setDataSource(uri.path) else r.setDataSource(context, uri)
            return if (data.type == MediaType.VIDEO) {
                // A frame a little in, to skip black intros; scaled by the decoder when possible.
                val at = 3_000_000L
                r.getScaledFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, target, target)
                    ?: r.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, target, target)
            } else {
                r.embeddedPicture?.let { decodeSampled(it, target) }
            }
        } catch (e: Exception) {
            return null
        } finally {
            runCatching { r.release() }
        }
    }

    private fun decodeSampled(bytes: ByteArray, target: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= target && bounds.outHeight / (sample * 2) >= target) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    class Factory(private val context: Context) : Fetcher.Factory<MediaThumb> {
        override fun create(data: MediaThumb, options: Options, imageLoader: ImageLoader): Fetcher =
            ThumbnailFetcher(context, data, options, imageLoader.diskCache)
    }

    companion object {
        const val MAX_PX = 480
        private const val PARALLEL = 2
        private val permits = Semaphore(PARALLEL)

        /** Audio without embedded art: don't retry on every bind (process lifetime). */
        private val noArt: MutableSet<String> = Collections.synchronizedSet(HashSet())

        fun imageLoader(context: Context, cacheMb: Int = 256): ImageLoader = ImageLoader.Builder(context)
            .components { add(Factory(context.applicationContext)) }
            .memoryCache { MemoryCache.Builder(context).maxSizePercent(0.15).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("thumbnails"))
                    .maxSizeBytes(cacheMb * 1024L * 1024L)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
