package com.trulyfreemusic.opengroove.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection

/** Routes only Home Music references through an HTTP client that never follows redirects. */
@UnstableApi
internal class HomeMusicDataSourceFactory(
    private val otherSources: DataSource.Factory,
    private val resolveHomeMusic: (Uri) -> Uri,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = HomeMusicDataSource(otherSources, resolveHomeMusic)
}

internal fun openHomeMusicConnection(url: String, position: Long = 0, length: Long = C.LENGTH_UNSET.toLong()): HttpURLConnection {
    val opened = try {
        java.net.URI(url).toURL().openConnection() as HttpURLConnection
    } catch (_: Exception) {
        throw IOException("Invalid Home Music URL")
    }
    opened.instanceFollowRedirects = false
    opened.connectTimeout = 8_000
    opened.readTimeout = 30_000
    opened.setRequestProperty("Accept", "audio/mpeg, audio/*;q=0.9, */*;q=0.1")
    if (position > 0 || length != C.LENGTH_UNSET.toLong()) {
        val end = if (length == C.LENGTH_UNSET.toLong()) "" else "${position + length - 1}"
        opened.setRequestProperty("Range", "bytes=$position-$end")
    }
    return opened
}

internal fun skipHomeMusicBytes(input: InputStream, byteCount: Long) {
    var remaining = byteCount
    val buffer = ByteArray(8_192)
    while (remaining > 0) {
        val skipped = input.skip(remaining)
        if (skipped > 0) {
            remaining -= skipped
        } else {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) throw IOException("Home Music stream ended before the requested position")
            remaining -= read
        }
    }
}

@UnstableApi
private class HomeMusicDataSource(
    private val otherSources: DataSource.Factory,
    private val resolveHomeMusic: (Uri) -> Uri,
) : DataSource {
    private var delegate: DataSource? = null
    private var connection: HttpURLConnection? = null
    private var input: java.io.InputStream? = null
    private var openedSpec: DataSpec? = null
    private var bytesRemaining = C.LENGTH_UNSET.toLong()
    private var transferred = false
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        delegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        if (dataSpec.uri.scheme != "home-music") {
            val source = otherSources.createDataSource()
            delegate = source
            listeners.forEach(source::addTransferListener)
            return source.open(dataSpec)
        }

        val target = resolveHomeMusic(dataSpec.uri)
        if (target.scheme != "https" && target.scheme != "http") throw IOException("Invalid Home Music URL")
        val opened = openHomeMusicConnection(target.toString(), dataSpec.position, dataSpec.length)

        listeners.forEach { it.onTransferInitializing(this, dataSpec, true) }
        connection = opened
        try {
            opened.connect()
            val status = opened.responseCode
            if (status != HttpURLConnection.HTTP_OK && status != HttpURLConnection.HTTP_PARTIAL) {
                throw HomeMusicStreamException("Home Music stream request failed with HTTP $status")
            }
            if (status == HttpURLConnection.HTTP_PARTIAL) {
                val contentRange = opened.getHeaderField("Content-Range")
                    ?: throw HomeMusicStreamException("Invalid Home Music byte range")
                val rangeStart = CONTENT_RANGE.matchEntire(contentRange)?.groupValues?.get(1)?.toLongOrNull()
                if (rangeStart != dataSpec.position) throw HomeMusicStreamException("Invalid Home Music byte range")
            }
            input = opened.inputStream
            if (status == HttpURLConnection.HTTP_OK && dataSpec.position > 0) skipHomeMusicBytes(input!!, dataSpec.position)
            val responseLength = opened.getHeaderField("Content-Length")?.toLongOrNull() ?: C.LENGTH_UNSET.toLong()
            val availableLength = if (status == HttpURLConnection.HTTP_OK && responseLength != C.LENGTH_UNSET.toLong())
                (responseLength - dataSpec.position).coerceAtLeast(0L) else responseLength
            bytesRemaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) availableLength else
                if (availableLength == C.LENGTH_UNSET.toLong()) dataSpec.length else minOf(availableLength, dataSpec.length)
            openedSpec = dataSpec
            listeners.forEach { it.onTransferStart(this, dataSpec, true) }
            transferred = true
            return bytesRemaining
        } catch (error: HomeMusicStreamException) {
            opened.disconnect()
            connection = null
            throw error
        } catch (_: Exception) {
            opened.disconnect()
            connection = null
            throw IOException("Home Music stream is unavailable")
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val limit = if (bytesRemaining == C.LENGTH_UNSET.toLong()) length else minOf(length.toLong(), bytesRemaining).toInt()
        val count = input?.read(buffer, offset, limit) ?: return C.RESULT_END_OF_INPUT
        if (count == -1) {
            if (bytesRemaining != C.LENGTH_UNSET.toLong() && bytesRemaining > 0) throw IOException("Unexpected end of Home Music stream")
            return C.RESULT_END_OF_INPUT
        }
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= count
        listeners.forEach { it.onBytesTransferred(this, openedSpec!!, true, count) }
        return count
    }

    override fun getUri(): Uri? = delegate?.uri ?: openedSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate?.responseHeaders
        ?: connection?.headerFields?.filterKeys { it != null }?.mapKeys { it.key!! }.orEmpty()

    override fun close() {
        try {
            delegate?.close()
            input?.close()
        } finally {
            delegate = null
            input = null
            connection?.disconnect()
            connection = null
            if (transferred) listeners.forEach { it.onTransferEnd(this, openedSpec!!, true) }
            transferred = false
            openedSpec = null
            bytesRemaining = C.LENGTH_UNSET.toLong()
        }
    }

    private companion object {
        val CONTENT_RANGE = Regex("bytes (\\d+)-\\d+/(?:\\d+|\\*)")
    }
}

private class HomeMusicStreamException(message: String) : IOException(message)
