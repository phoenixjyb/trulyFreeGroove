package com.trulyfreemusic.opengroove.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private val videoHttp = OkHttpClient.Builder()
    .followRedirects(false)
    .followSslRedirects(false)
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()

/** Lives for one Watch selection, including any Activity recreation caused by rotation. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class KidsVideoSession(
    context: Context,
    private val scope: CoroutineScope,
    private val loadSource: suspend () -> KidsVideoSource,
    initialPositionMs: Long,
) {
    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(AudioAttributes.DEFAULT, true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    var loading by mutableStateOf(true)
        private set
    var failed by mutableStateOf(false)
        private set
    var hasNoLyricsVersion by mutableStateOf(false)
        private set
    var lyrics by mutableStateOf(true)
        private set
    var landscapeVideo by mutableStateOf(false)
        private set
    var fullscreen by mutableStateOf(false)
    var fill by mutableStateOf(false)
    var previousOrientation: Int? = null

    private var source: KidsVideoSource? = null
    private var opening: Job? = null
    private var pendingPositionMs = initialPositionMs
    private var released = false
    private var foreground = false
    private var playOnResume = true
    private var wasPlayingBeforePause = false

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (source != null) loading = playbackState == Player.STATE_BUFFERING
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    landscapeVideo = videoSize.width * videoSize.pixelWidthHeightRatio > videoSize.height
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
                loading = false
            }
        })
        requestSource()
    }

    fun positionForListen(): Long = when {
        player.playbackState == Player.STATE_ENDED -> 0L
        player.mediaItemCount == 0 -> pendingPositionMs
        else -> player.currentPosition.coerceAtLeast(0L)
    }

    fun onResume() {
        if (released) return
        foreground = true
        if (source != null && playOnResume && !failed) player.play()
        wasPlayingBeforePause = false
    }

    fun onPause() {
        if (released || !foreground) return
        wasPlayingBeforePause = player.playWhenReady || (loading && source == null && playOnResume)
        foreground = false
        playOnResume = false
        player.pause()
    }

    fun onConfigurationChange() {
        // The previous window pauses before detaching. Only recreation restores
        // its playing state. Returning from Home or the lock screen stays paused.
        playOnResume = wasPlayingBeforePause
    }

    fun retry() {
        pendingPositionMs = positionForListen()
        playOnResume = true
        requestSource()
    }

    fun selectLyrics(enabled: Boolean) {
        val access = source ?: return
        if (lyrics == enabled || !hasNoLyricsVersion || loading || failed) return
        pendingPositionMs = positionForListen()
        playOnResume = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        lyrics = enabled
        prepare(access)
    }

    fun release() {
        if (released) return
        released = true
        opening?.cancel()
        source = null
        player.release()
    }

    private fun requestSource() {
        opening?.cancel()
        source = null
        failed = false
        loading = true
        opening = scope.launch {
            try {
                val access = loadSource()
                source = access
                hasNoLyricsVersion = access.hasNoLyricsVersion
                if (!hasNoLyricsVersion) lyrics = true
                prepare(access)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failed = true
                loading = false
            }
        }
    }

    private fun prepare(access: KidsVideoSource) {
        val dataSource = OkHttpDataSource.Factory(videoHttp).setDefaultRequestProperties(access.requestHeaders)
        val item = MediaItem.Builder()
            .setUri(access.url(lyrics))
            .setMimeType(MimeTypes.VIDEO_MP4)
            .build()
        val media = ProgressiveMediaSource.Factory(dataSource).createMediaSource(item)
        loading = true
        failed = false
        player.setMediaSource(media, pendingPositionMs)
        player.playWhenReady = foreground && playOnResume
        player.prepare()
    }
}
