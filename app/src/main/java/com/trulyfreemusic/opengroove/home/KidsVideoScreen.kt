package com.trulyfreemusic.opengroove.home

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as ContentText
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.trulyfreemusic.opengroove.localization.LocalizedText as Text
import com.trulyfreemusic.opengroove.localization.uiLabel
import com.trulyfreemusic.opengroove.model.Track

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun KidsVideoScreen(
    track: Track,
    video: KidsVideoSession,
    pauseBackgroundPlayback: () -> Unit,
    onBack: () -> Unit,
    onListen: (Long) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val pauseBackground by rememberUpdatedState(pauseBackgroundPlayback)
    val player = video.player
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }

    DisposableEffect(video, activity, lifecycle) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady) pauseBackground()
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> video.onResume()
                Lifecycle.Event.ON_PAUSE -> video.onPause()
                Lifecycle.Event.ON_DESTROY -> if (activity?.isChangingConfigurations == true) {
                    video.onConfigurationChange()
                }
                else -> Unit
            }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            if (activity?.isChangingConfigurations == true) video.onConfigurationChange()
        }
    }
    KidsVideoWindow(activity, video)

    fun leave() {
        if (video.fullscreen) {
            video.fill = false
            video.fullscreen = false
        } else {
            onBack()
        }
    }

    BackHandler(onBack = ::leave)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().then(
                if (video.fullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            ),
        ) {
            if (!video.fullscreen) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = ::leave) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, uiLabel("Back"))
                    }
                    ContentText(
                        track.title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = { onListen(video.positionForListen()) }) { Text("Listen") }
                    IconButton(onClick = { video.fullscreen = true }) {
                        Icon(Icons.Rounded.Fullscreen, uiLabel("Full screen"))
                    }
                }
            }

            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            setShowNextButton(false)
                            setShowPreviousButton(false)
                            controllerShowTimeoutMs = 3_000
                            controllerHideOnTouch = true
                            setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                                controlsVisible = visibility == View.VISIBLE
                            })
                        }
                    },
                    update = { view ->
                        view.keepScreenOn = isPlaying
                        view.resizeMode = if (video.fill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    },
                    onRelease = { it.player = null },
                )
                if (video.loading) CircularProgressIndicator(color = Color.White)
                if (video.failed) {
                    Column(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("This video is unavailable.")
                        TextButton(onClick = video::retry) { Text("Retry") }
                    }
                }
                if (video.fullscreen && controlsVisible) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd)
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .padding(8.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VideoSizeChips(video)
                            IconButton(onClick = ::leave) {
                                Icon(Icons.Rounded.FullscreenExit, uiLabel("Exit full screen"))
                            }
                        }
                    }
                }
            }

            if (!video.fullscreen && video.hasNoLyricsVersion) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(true, false).forEach { withLyrics ->
                        FilterChip(
                            selected = video.lyrics == withLyrics,
                            enabled = !video.loading && !video.failed,
                            onClick = { video.selectLyrics(withLyrics) },
                            label = { Text(if (withLyrics) "Lyrics on" else "Lyrics off") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoSizeChips(video: KidsVideoSession) {
    FilterChip(
        selected = !video.fill,
        onClick = { video.fill = false },
        label = { Text("Fit") },
    )
    FilterChip(
        selected = video.fill,
        onClick = { video.fill = true },
        label = { Text("Fill") },
    )
}
