package com.trulyfreemusic.opengroove.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

// Bound both compressed bytes and decoded dimensions, even when the server ignores size.
internal fun readCoverBytes(input: InputStream): ByteArray? {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) return bytes.toByteArray()
        if (bytes.size() + count > 2 * 1024 * 1024) return null
        bytes.write(buffer, 0, count)
    }
}

/** One memory cache per login. No signed URL passes through Compose, Coil or a disk cache. */
internal class HomeArtwork(private val client: HomeMusicClient) {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    // Bound parallelism and coalesce requests for the same cover across the player and grid.
    private val locks = Array(4) { Mutex() }

    private val cacheRevision = MutableStateFlow(0L)

    // Paused controls can use artwork loaded elsewhere without requesting it themselves.
    suspend fun awaitCached(reference: String): Bitmap =
        cacheRevision.mapNotNull { cached(reference) }.first()

    fun cached(reference: String): Bitmap? = cache.get(reference)

    suspend fun load(reference: String): Bitmap? = withContext(Dispatchers.IO) {
        locks[reference.hashCode().mod(locks.size)].withLock {
            cached(reference) ?: try {
                fetch(reference)?.also {
                    cache.put(reference, it)
                    cacheRevision.update { revision -> revision + 1 }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // Missing artwork must not prevent browsing or playback.
            }
        }
    }

    private fun fetch(reference: String): Bitmap? {
        val connection = URI(client.coverUrl(reference)).toURL().openConnection() as HttpURLConnection
        val bytes = try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = 6_000
            connection.readTimeout = 8_000
            if (connection.responseCode != 200 || connection.contentType?.startsWith("image/") != true) return null
            connection.inputStream.use(::readCoverBytes) ?: return null
        } finally {
            connection.disconnect()
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth !in 1..4096 || options.outHeight !in 1..4096) return null
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 768) options.inSampleSize *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}

@Composable
internal fun HomeCover(
    artwork: HomeArtwork?,
    reference: String,
    modifier: Modifier,
    allowNetwork: Boolean = true,
) {
    val colors = listOf(Color(0xFF6550B4), Color(0xFF332359))
    Box(modifier.background(Brush.linearGradient(colors)), contentAlignment = Alignment.Center) {
        val source = artwork?.takeIf { reference.startsWith("home-cover://") }
        var bitmap by remember(source, reference) { mutableStateOf(source?.cached(reference)) }
        if (source != null && bitmap == null) {
            LaunchedEffect(source, reference, allowNetwork) {
                bitmap = if (allowNetwork) source.load(reference) else source.awaitCached(reference)
            }
        }
        val cover = bitmap
        if (cover == null) {
            Icon(Icons.Rounded.Album, null, Modifier.fillMaxSize(.48f), tint = Color(0xFFDFD3FF))
        } else {
            Image(cover.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
