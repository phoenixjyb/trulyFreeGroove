package com.trulyfreemusic.opengroove

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as MaterialText
import com.trulyfreemusic.opengroove.localization.LocalizedText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.trulyfreemusic.opengroove.home.HOME_UNAVAILABLE
import com.trulyfreemusic.opengroove.home.HomeBanner
import com.trulyfreemusic.opengroove.localization.uiLabel
import com.trulyfreemusic.opengroove.home.HomeMusicScreen
import com.trulyfreemusic.opengroove.home.HomeMusicViewModel
import com.trulyfreemusic.opengroove.home.KidsPlaylistScreen
import com.trulyfreemusic.opengroove.home.KidsPlaylistShortcut
import com.trulyfreemusic.opengroove.home.KidsVideoScreen
import com.trulyfreemusic.opengroove.model.Track
import com.trulyfreemusic.opengroove.data.SearchLanguage
import com.trulyfreemusic.opengroove.localization.UiLanguage
import com.trulyfreemusic.opengroove.localization.UiLanguagePreferences
import com.trulyfreemusic.opengroove.localization.UiLanguageSelector
import com.trulyfreemusic.opengroove.playback.PlaybackCommands
import com.trulyfreemusic.opengroove.playback.PlaybackService
import com.trulyfreemusic.opengroove.playback.MusicMiniPlayer
import com.trulyfreemusic.opengroove.playback.MusicPlaybackStatus
import com.trulyfreemusic.opengroove.playback.MusicPlayerScreen
import com.trulyfreemusic.opengroove.playback.toMediaItem
import com.trulyfreemusic.opengroove.playback.toPodcastEpisodeOrNull
import com.trulyfreemusic.opengroove.playback.toRadioStationOrNull
import com.trulyfreemusic.opengroove.playback.toTrackOrNull
import com.trulyfreemusic.opengroove.podcast.PodcastBrowseScreen
import com.trulyfreemusic.opengroove.podcast.PodcastEpisode
import com.trulyfreemusic.opengroove.podcast.PodcastMiniPlayer
import com.trulyfreemusic.opengroove.podcast.PodcastPlayerScreen
import com.trulyfreemusic.opengroove.podcast.podcastSleepDurationMs
import com.trulyfreemusic.opengroove.radio.RadioBrowseScreen
import com.trulyfreemusic.opengroove.radio.RadioMiniPlayer
import com.trulyfreemusic.opengroove.radio.RadioPlayerScreen
import com.trulyfreemusic.opengroove.radio.RadioStation
import com.trulyfreemusic.opengroove.ui.MainViewModel
import com.trulyfreemusic.opengroove.youtube.YouTubeBrowseScreen
import com.trulyfreemusic.opengroove.youtube.YouTubeVideo
import com.trulyfreemusic.opengroove.youtube.YouTubeWatchScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.trulyfreemusic.opengroove.model.PlaybackMode
import com.trulyfreemusic.opengroove.home.HomeCover
import com.trulyfreemusic.opengroove.home.HomeArtwork

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(UiLanguagePreferences.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OpenGrooveTheme { OpenGrooveApp() } }
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFBBA1FF),
    onPrimary = Color(0xFF1E1039),
    secondary = Color(0xFFBCAEFF),
    onSecondary = Color(0xFF2D2360),
    tertiary = Color(0xFF8FFFC1),
    onTertiary = Color(0xFF003823),
    background = Color(0xFF120F1C),
    onBackground = Color(0xFFF5F1FF),
    surface = Color(0xFF201A2E),
    onSurface = Color(0xFFF5F1FF),
    surfaceVariant = Color(0xFF2A2238),
    onSurfaceVariant = Color(0xFFD2C8DA),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outlineVariant = Color(0xFF4B4451),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF5E46C8),
    onPrimary = Color.White,
    secondary = Color(0xFF00658A),
    onSecondary = Color.White,
    tertiary = Color(0xFF006C4C),
    onTertiary = Color.White,
    background = Color(0xFFFFF9FF),
    onBackground = Color(0xFF1D1A20),
    surface = Color(0xFFFFF9FF),
    onSurface = Color(0xFF1D1A20),
    surfaceVariant = Color(0xFFECE6F0),
    onSurfaceVariant = Color(0xFF49454F),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outlineVariant = Color(0xFFCAC4D0),
)

@Composable
private fun OpenGrooveTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        val activity = view.context as? MainActivity ?: return@SideEffect
        WindowCompat.getInsetsController(activity.window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content,
    )
}

private enum class AppSection { DISCOVER, YOUTUBE, RADIO, PODCASTS, LIBRARY }

@Composable
private fun OpenGrooveApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val homeViewModel: HomeMusicViewModel = viewModel()
    val homeState by homeViewModel.state.collectAsStateWithLifecycle()
    val kidsState by homeViewModel.kidsState.collectAsStateWithLifecycle()
    val browseStateHolder = rememberSaveableStateHolder()
    var showHomeMusic by rememberSaveable { mutableStateOf(false) }
    val uiLanguage = UiLanguagePreferences.current(context)
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val radioState by viewModel.radioState.collectAsStateWithLifecycle()
    val savedStations by viewModel.savedStations.collectAsStateWithLifecycle()
    val recentStations by viewModel.recentStations.collectAsStateWithLifecycle()
    val podcastState by viewModel.podcastState.collectAsStateWithLifecycle()
    val podcastSubscriptions by viewModel.podcastSubscriptions.collectAsStateWithLifecycle()
    val unplayedPodcastEpisodes by viewModel.unplayedPodcastEpisodes.collectAsStateWithLifecycle()
    val youtubeState by viewModel.youtubeState.collectAsStateWithLifecycle()
    val savedYouTubeVideos by viewModel.savedYouTubeVideos.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(AppSection.DISCOVER) }
    var addTrack by remember { mutableStateOf<Track?>(null) }
    var queueTrack by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var currentStation by remember { mutableStateOf<RadioStation?>(null) }
    var currentPodcast by remember { mutableStateOf<PodcastEpisode?>(null) }
    var currentYouTubeVideo by remember { mutableStateOf<YouTubeVideo?>(null) }
    var musicQueue by remember { mutableStateOf(emptyList<Track>()) }
    var musicQueueIndex by remember { mutableIntStateOf(-1) }
    var showMusicPlayer by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var radioQueue by remember { mutableStateOf(emptyList<RadioStation>()) }
    var showRadioPlayer by remember { mutableStateOf(false) }
    var showPodcastPlayer by remember { mutableStateOf(false) }
    var podcastQueue by remember { mutableStateOf(emptyList<PodcastEpisode>()) }
    var podcastQueueIndex by remember { mutableIntStateOf(-1) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var sleepTimerEndAtMs by remember { mutableLongStateOf(0L) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var musicStatus by remember { mutableStateOf(MusicPlaybackStatus.PAUSED) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var player by remember { mutableStateOf<MediaController?>(null) }

    fun reflectMusicQueue(controller: Player) {
        val reflected = buildList {
            for (index in 0 until controller.mediaItemCount) {
                val track = controller.getMediaItemAt(index).toTrackOrNull() ?: return@buildList
                add(track)
            }
        }
        musicQueue = if (reflected.size == controller.mediaItemCount) reflected else emptyList()
        musicQueueIndex = if (musicQueue.isEmpty()) -1 else controller.currentMediaItemIndex
        shuffleEnabled = controller.shuffleModeEnabled
        repeatMode = controller.repeatMode
    }

    fun reflectPodcastQueue(controller: Player) {
        podcastQueue = buildList {
            for (index in 0 until controller.mediaItemCount) {
                controller.getMediaItemAt(index).toPodcastEpisodeOrNull()?.let(::add)
            }
        }
        podcastQueueIndex = if (podcastQueue.isEmpty()) -1 else controller.currentMediaItemIndex
    }

    fun querySleepTimer(controller: MediaController) {
        val resultFuture = controller.sendCustomCommand(PlaybackCommands.getSleepTimer, Bundle.EMPTY)
        resultFuture.addListener(
            {
                runCatching { resultFuture.get() }.onSuccess { result ->
                    if (result.resultCode == SessionResult.RESULT_SUCCESS) {
                        sleepTimerEndAtMs = result.extras.getLong(PlaybackCommands.EXTRA_END_AT_MS)
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun reflectMediaItem(mediaItem: MediaItem?) {
        val track = mediaItem?.toTrackOrNull()
        val station = mediaItem?.toRadioStationOrNull()
        val podcast = mediaItem?.toPodcastEpisodeOrNull()
        if (podcast == null) sleepTimerEndAtMs = 0L
        when {
            mediaItem == null -> {
                currentTrack = null
                currentStation = null
                currentPodcast = null
                showMusicPlayer = false
            }
            track != null -> {
                currentTrack = track
                currentStation = null
                currentPodcast = null
                showRadioPlayer = false
                showPodcastPlayer = false
            }
            station != null -> {
                currentTrack = null
                currentStation = station
                currentPodcast = null
                showMusicPlayer = false
                showPodcastPlayer = false
            }
            podcast != null -> {
                currentTrack = null
                currentStation = null
                currentPodcast = podcast
                showMusicPlayer = false
                showRadioPlayer = false
            }
        }
    }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, token).buildAsync()
        controllerFuture.addListener(
            {
                runCatching { controllerFuture.get() }
                    .onSuccess { controller ->
                        reflectMediaItem(controller.currentMediaItem)
                        positionMs = controller.currentPosition.coerceAtLeast(0L)
                        durationMs = controller.duration.takeIf { it > 0L }
                            ?: currentTrack?.let { it.durationSeconds * 1_000L }
                            ?: currentPodcast?.durationMs ?: 0L
                        shuffleEnabled = controller.shuffleModeEnabled
                        repeatMode = controller.repeatMode
                        isPlaying = controller.isPlaying
                        isBuffering = controller.playbackState == Player.STATE_BUFFERING
                        playbackSpeed = controller.playbackParameters.speed
                        reflectMusicQueue(controller)
                        reflectPodcastQueue(controller)
                        querySleepTimer(controller)
                        player = controller
                    }
                    .onFailure {
                        playerError = "The playback service could not start. Reopen OpenGroove and try again."
                    }
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            player = null
            MediaController.releaseFuture(controllerFuture)
        }
    }

    DisposableEffect(player) {
        val activePlayer = player ?: return@DisposableEffect onDispose { }
        fun updateMusicStatus() {
            musicStatus = when {
                activePlayer.playerError != null -> MusicPlaybackStatus.FAILED
                activePlayer.playbackState == Player.STATE_ENDED -> MusicPlaybackStatus.ENDED
                activePlayer.isPlaying -> MusicPlaybackStatus.PLAYING
                activePlayer.playWhenReady && activePlayer.playbackState == Player.STATE_BUFFERING ->
                    MusicPlaybackStatus.BUFFERING
                else -> MusicPlaybackStatus.PAUSED
            }
        }
        updateMusicStatus()
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                updateMusicStatus()
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = when {
                    currentStation != null -> "This stream is unavailable right now. Retry it or try the next station."
                    currentPodcast != null -> "This podcast episode is unavailable from its publisher right now."
                    currentTrack?.providerName == "Home Music" -> HOME_UNAVAILABLE
                    else -> "This track is unavailable right now."
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) playerError = null
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                reflectMediaItem(mediaItem)
                reflectMusicQueue(activePlayer)
                reflectPodcastQueue(activePlayer)
                positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
                durationMs = currentTrack?.let { it.durationSeconds * 1_000L } ?: currentPodcast?.durationMs ?: 0L
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                reflectMusicQueue(activePlayer)
                reflectPodcastQueue(activePlayer)
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                playbackSpeed = playbackParameters.speed
            }

            override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                shuffleEnabled = enabled
            }

            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
            }
        }
        activePlayer.addListener(listener)
        onDispose {
            activePlayer.removeListener(listener)
        }
    }

    LaunchedEffect(isPlaying, currentTrack, currentPodcast, player) {
        val activePlayer = player ?: return@LaunchedEffect
        while (currentTrack != null || currentPodcast != null) {
            positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
            if (activePlayer.duration > 0L) durationMs = activePlayer.duration
            delay(if (isPlaying) 1_000 else 2_000)
        }
    }

    fun savePodcastProgress() {
        val episode = currentPodcast ?: return
        val activePlayer = player ?: return
        val playerDurationMs = activePlayer.duration.takeIf { it > 0L } ?: 0L
        viewModel.updatePodcastProgress(
            episode.episodeId,
            activePlayer.currentPosition,
            maxOf(playerDurationMs, episode.durationMs),
        )
    }

    fun playMusicQueue(tracks: List<Track>, requestedIndex: Int = 0, requestedPositionMs: Long = 0L) {
        val requestedTrack = tracks.getOrNull(requestedIndex) ?: return
        if (!kidsState.showDetails) homeViewModel.dismissKidsPlaylist()
        if (!requestedTrack.isDirectPlaybackAllowed()) {
            context.openUrl(requestedTrack.sourceUrl)
            return
        }
        val playableTracks = tracks.filter(Track::isDirectPlaybackAllowed)
        val startIndex = tracks.subList(0, requestedIndex).count(Track::isDirectPlaybackAllowed)
        val activePlayer = player
        if (activePlayer == null) {
            playerError = "The player is still starting. Try again in a moment."
            return
        }
        savePodcastProgress()
        currentTrack = requestedTrack
        currentStation = null
        currentPodcast = null
        showMusicPlayer = tracks.size > 1
        showRadioPlayer = false
        showPodcastPlayer = false
        playerError = null
        durationMs = requestedTrack.durationSeconds * 1_000L
        val startPositionMs = requestedPositionMs.takeIf { it in 0 until durationMs } ?: 0L
        positionMs = startPositionMs
        try {
            activePlayer.setMediaItems(playableTracks.map(Track::toMediaItem), startIndex, startPositionMs)
            activePlayer.setPlaybackSpeed(1f)
            activePlayer.prepare()
            activePlayer.play()
        } catch (_: RuntimeException) {
            activePlayer.stop()
            activePlayer.clearMediaItems()
            playerError = "This track cannot be played on this device."
        }
    }

    LaunchedEffect(kidsState) {
        val tracks = homeViewModel.takeKidsPlayback(kidsState)
        if (tracks.isNotEmpty()) {
            if (player == null) {
                homeViewModel.showKidsPlaybackError("The player is still starting. Try again in a moment.")
            } else {
                playMusicQueue(tracks)
            }
        }
    }

    fun play(track: Track) = playMusicQueue(listOf(track))

    fun enqueueMusicTrack(track: Track, playNext: Boolean) {
        if (!track.isDirectPlaybackAllowed()) {
            context.openUrl(track.sourceUrl)
            return
        }
        val activePlayer = player
        if (activePlayer == null) {
            playerError = "The player is still starting. Try again in a moment."
            return
        }
        if (currentTrack == null || musicQueue.isEmpty()) {
            play(track)
            return
        }
        val insertIndex = if (playNext) activePlayer.currentMediaItemIndex + 1 else activePlayer.mediaItemCount
        activePlayer.addMediaItem(insertIndex.coerceIn(0, activePlayer.mediaItemCount), track.toMediaItem())
    }

    fun jumpToMusic(index: Int) {
        val activePlayer = player ?: return
        if (index !in 0 until activePlayer.mediaItemCount || musicQueue.isEmpty()) return
        activePlayer.seekToDefaultPosition(index)
        if (activePlayer.playbackState == Player.STATE_IDLE) activePlayer.prepare()
        activePlayer.play()
    }

    fun moveMusicQueueItem(fromIndex: Int, toIndex: Int) {
        val activePlayer = player ?: return
        if (fromIndex !in 0 until activePlayer.mediaItemCount || toIndex !in 0 until activePlayer.mediaItemCount) return
        activePlayer.moveMediaItem(fromIndex, toIndex)
    }

    fun removeMusicQueueItem(index: Int) {
        val activePlayer = player ?: return
        if (index !in 0 until activePlayer.mediaItemCount || musicQueue.isEmpty()) return
        activePlayer.removeMediaItem(index)
        if (activePlayer.mediaItemCount == 0) showMusicPlayer = false
    }

    fun clearMusicQueue() {
        val activePlayer = player ?: return
        activePlayer.stop()
        activePlayer.clearMediaItems()
        showMusicPlayer = false
    }

    fun toggleShuffle() {
        val activePlayer = player ?: return
        if (musicQueue.size < 2) return
        activePlayer.shuffleModeEnabled = !activePlayer.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val activePlayer = player ?: return
        activePlayer.repeatMode = when (activePlayer.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playStation(station: RadioStation) {
        if (!station.isPlayable()) return
        val activePlayer = player
        if (activePlayer == null) {
            playerError = "The player is still starting. Try again in a moment."
            return
        }
        savePodcastProgress()
        currentTrack = null
        currentStation = station
        currentPodcast = null
        showMusicPlayer = false
        showPodcastPlayer = false
        playerError = null
        radioQueue = when {
            radioState.stations.any { it.id == station.id } -> radioState.stations
            savedStations.any { it.id == station.id } -> savedStations
            recentStations.any { it.id == station.id } -> recentStations
            else -> listOf(station)
        }
        showRadioPlayer = true
        try {
            activePlayer.setMediaItem(station.toMediaItem())
            activePlayer.setPlaybackSpeed(1f)
            activePlayer.prepare()
            activePlayer.play()
            viewModel.registerStationClick(station.id)
            viewModel.recordRecentStation(station)
        } catch (_: RuntimeException) {
            activePlayer.stop()
            activePlayer.clearMediaItems()
            playerError = "This station uses a stream format that is not available right now. Try another station."
        }
    }

    fun playPodcast(episode: PodcastEpisode) {
        if (!episode.isPlayable()) return
        val activePlayer = player
        if (activePlayer == null) {
            playerError = "The player is still starting. Try again in a moment."
            return
        }
        savePodcastProgress()
        currentTrack = null
        currentStation = null
        currentPodcast = episode
        showMusicPlayer = false
        showRadioPlayer = false
        showPodcastPlayer = true
        playerError = null
        positionMs = episode.positionMs.coerceAtLeast(0L)
        durationMs = episode.durationMs.coerceAtLeast(1L)
        try {
            activePlayer.setMediaItem(episode.toMediaItem())
            activePlayer.prepare()
            if (episode.positionMs > 0L) activePlayer.seekTo(episode.positionMs)
            activePlayer.play()
        } catch (_: RuntimeException) {
            activePlayer.stop()
            activePlayer.clearMediaItems()
            playerError = "This publisher audio stream cannot be played on this device."
        }
    }

    fun watchYouTube(video: YouTubeVideo) {
        if (!video.isWatchable()) return
        savePodcastProgress()
        player?.run {
            pause()
            stop()
            clearMediaItems()
        }
        currentTrack = null
        currentStation = null
        currentPodcast = null
        showMusicPlayer = false
        showRadioPlayer = false
        showPodcastPlayer = false
        playerError = null
        currentYouTubeVideo = video
    }

    fun addPodcastToQueue(episode: PodcastEpisode) {
        val activePlayer = player
        if (activePlayer == null) {
            playerError = "The player is still starting. Try again in a moment."
            return
        }
        if (currentPodcast == null || activePlayer.mediaItemCount == 0) {
            playPodcast(episode)
            return
        }
        if (podcastQueue.any { it.episodeId == episode.episodeId }) return
        activePlayer.addMediaItem(episode.toMediaItem())
    }

    fun setPodcastSpeed(speed: Float) {
        if (currentPodcast == null || speed !in 0.5f..2f) return
        player?.setPlaybackSpeed(speed)
    }

    fun setSleepTimer(minutes: Int?) {
        val activePlayer = player ?: return
        val sleepDurationMs = runCatching { podcastSleepDurationMs(minutes) }.getOrElse { return }
        val resultFuture = activePlayer.sendCustomCommand(
            PlaybackCommands.setSleepTimer,
            PlaybackCommands.timerArguments(sleepDurationMs),
        )
        resultFuture.addListener(
            {
                runCatching { resultFuture.get() }
                    .onSuccess { result ->
                        if (result.resultCode == SessionResult.RESULT_SUCCESS) {
                            sleepTimerEndAtMs = result.extras.getLong(PlaybackCommands.EXTRA_END_AT_MS)
                        } else {
                            playerError = "The sleep timer is unavailable in this playback session."
                        }
                    }
                    .onFailure { playerError = "The sleep timer could not be changed." }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun jumpToPodcast(index: Int) {
        val activePlayer = player ?: return
        if (index !in 0 until activePlayer.mediaItemCount) return
        savePodcastProgress()
        activePlayer.seekToDefaultPosition(index)
        activePlayer.play()
    }

    fun removePodcastFromQueue(index: Int) {
        val activePlayer = player ?: return
        if (index !in 0 until activePlayer.mediaItemCount || index == activePlayer.currentMediaItemIndex) return
        activePlayer.removeMediaItem(index)
    }

    fun togglePlayback() {
        val controller = player ?: return
        if (currentTrack != null || currentPodcast != null) {
            when (controller.playbackState) {
                Player.STATE_IDLE -> {
                    playerError = null
                    controller.prepare()
                }
                Player.STATE_ENDED -> controller.seekToDefaultPosition()
                Player.STATE_READY -> Unit // Use the play/pause toggle below.
                Player.STATE_BUFFERING -> if (controller.playWhenReady) {
                    controller.pause()
                    return
                }
            }
        }
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun retryStation(station: RadioStation) {
        val activePlayer = player
        if (activePlayer == null || activePlayer.mediaItemCount == 0) {
            playStation(station)
            return
        }
        playerError = null
        activePlayer.prepare()
        activePlayer.play()
    }

    fun switchStation(delta: Int) {
        val station = currentStation ?: return
        val queue = radioQueue.ifEmpty { listOf(station) }
        val currentIndex = queue.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
        val nextIndex = (currentIndex + delta + queue.size) % queue.size
        playStation(queue[nextIndex])
    }

    BackHandler(enabled = showMusicPlayer) {
        showMusicPlayer = false
    }
    BackHandler(enabled = showRadioPlayer) {
        showRadioPlayer = false
    }
    BackHandler(enabled = showPodcastPlayer) {
        showPodcastPlayer = false
    }
    BackHandler(enabled = !showRadioPlayer && !showPodcastPlayer && podcastState.selectedShow != null) {
        viewModel.closePodcast()
    }

    fun backFromHomeMusic() {
        when {
            kidsState.showDetails || kidsState.loading -> homeViewModel.dismissKidsPlaylist()
            homeState.selectedAlbum != null -> homeViewModel.backToList()
            homeState.searching -> homeViewModel.returnToAlbums()
            else -> {
                homeViewModel.dismissKidsPlaylist()
                showHomeMusic = false
            }
        }
    }
    BackHandler(enabled = (showHomeMusic || kidsState.showDetails || kidsState.loading) &&
        !showMusicPlayer && !showRadioPlayer && !showPodcastPlayer) {
        backFromHomeMusic()
    }

    fun openSection(destination: AppSection) {
        homeViewModel.dismissKidsPlaylist()
        showHomeMusic = false
        section = destination
    }

    val kidsShortcut: @Composable () -> Unit = {
        KidsPlaylistShortcut(
            state = kidsState,
            onOpen = { homeViewModel.loadKidsPlaylist(showDetails = true) },
            onPlay = { homeViewModel.loadKidsPlaylist(showDetails = false) },
            onCancel = homeViewModel::dismissKidsPlaylist,
        )
    }

    val watchSelection = kidsState.watch
    if (watchSelection != null) {
        KidsVideoScreen(
            track = kidsState.tracks[watchSelection.index],
            video = watchSelection.video,
            pauseBackgroundPlayback = { player?.pause() },
            onBack = homeViewModel::closeKidsWatch,
            onListen = { watchedPositionMs ->
                homeViewModel.closeKidsWatch()
                playMusicQueue(kidsState.tracks, watchSelection.index, watchedPositionMs)
            },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
      Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        bottomBar = {
            Column {
                currentTrack?.let { track ->
                    MusicMiniPlayer(
                        track = track,
                        artwork = homeViewModel.artwork,
                        status = musicStatus,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        queueSize = musicQueue.size,
                        onOpen = { showMusicPlayer = true },
                        onSeek = { player?.seekTo(it) },
                        onPrevious = { player?.seekToPreviousMediaItem() },
                        onNext = { player?.seekToNextMediaItem() },
                        onToggle = ::togglePlayback,
                    )
                }
                currentStation?.let { station ->
                    RadioMiniPlayer(
                        station = station,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        onOpen = { showRadioPlayer = true },
                        onToggle = ::togglePlayback,
                    )
                }
                currentPodcast?.let { episode ->
                    PodcastMiniPlayer(
                        episode = episode,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        error = playerError,
                        onOpen = { showPodcastPlayer = true },
                        onSeek = { player?.seekTo(it) },
                        onToggle = ::togglePlayback,
                    )
                }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = section == AppSection.DISCOVER,
                        onClick = { openSection(AppSection.DISCOVER) },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                        label = { Text("Discover") },
                    )
                    NavigationBarItem(
                        selected = section == AppSection.YOUTUBE,
                        onClick = { openSection(AppSection.YOUTUBE) },
                        icon = { Icon(Icons.Rounded.SmartDisplay, contentDescription = null) },
                        label = { Text("YouTube") },
                    )
                    NavigationBarItem(
                        selected = section == AppSection.RADIO,
                        onClick = { openSection(AppSection.RADIO) },
                        icon = { Icon(Icons.Rounded.Radio, contentDescription = null) },
                        label = { Text("Radio") },
                    )
                    NavigationBarItem(
                        selected = section == AppSection.PODCASTS,
                        onClick = { openSection(AppSection.PODCASTS) },
                        icon = { Icon(Icons.Rounded.Podcasts, contentDescription = null) },
                        label = { Text("Podcasts") },
                    )
                    NavigationBarItem(
                        selected = section == AppSection.LIBRARY,
                        onClick = { openSection(AppSection.LIBRARY) },
                        icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
                        label = { Text("Library") },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background,
                        ),
                        endY = 900f,
                    ),
                )
                .padding(innerPadding),
        ) {
            if (kidsState.showDetails) browseStateHolder.SaveableStateProvider("kids") {
                KidsPlaylistScreen(
                    state = kidsState,
                    activeIndex = if (musicQueue == kidsState.tracks) musicQueueIndex else -1,
                    onBack = homeViewModel::dismissKidsPlaylist,
                    onRetry = { homeViewModel.loadKidsPlaylist(showDetails = true) },
                    onPlay = { tracks, index -> playMusicQueue(tracks, index) },
                    onWatch = { index ->
                        val track = kidsState.tracks[index]
                        val startPositionMs = if (currentTrack?.id == track.id && musicStatus != MusicPlaybackStatus.ENDED) {
                            player?.currentPosition?.coerceAtLeast(0L) ?: 0L
                        } else {
                            0L
                        }
                        savePodcastProgress()
                        player?.pause()
                        homeViewModel.openKidsWatch(index, startPositionMs)
                    },
                    onQueue = { queueTrack = it },
                )
            } else if (showHomeMusic) browseStateHolder.SaveableStateProvider("home-music") {
                LaunchedEffect(homeViewModel) { homeViewModel.onVisit() }
                HomeMusicScreen(
                    state = homeState,
                    artwork = homeViewModel.artwork,
                    currentTrack = currentTrack,
                    onBack = ::backFromHomeMusic,
                    onRetry = homeViewModel::retry,
                    onConnect = homeViewModel::connect,
                    onDisconnect = {
                        if (musicQueue.any { it.providerName == "Home Music" }) clearMusicQueue()
                        homeViewModel.disconnect()
                    },
                    onBrowse = homeViewModel::returnToAlbums,
                    onQuery = homeViewModel::setQuery,
                    onSearch = {
                        homeViewModel.dismissKidsPlaylist()
                        homeViewModel.search()
                    },
                    onAlbum = {
                        homeViewModel.dismissKidsPlaylist()
                        homeViewModel.openAlbum(it)
                    },
                    onMore = homeViewModel::loadMore,
                    onPlay = { tracks, index -> playMusicQueue(tracks, index) },
                    onQueue = { queueTrack = it },
                    kidsShortcut = kidsShortcut,
                )
            } else when (section) {
                AppSection.DISCOVER -> browseStateHolder.SaveableStateProvider("discover") {
                    DiscoverScreen(
                        query = searchState.query,
                        language = searchState.language,
                        tracks = searchState.tracks,
                        isLoading = searchState.isLoading,
                        error = searchState.error,
                        jamendoConfigured = viewModel.jamendoConfigured,
                        uiLanguage = uiLanguage,
                        kidsShortcut = kidsShortcut.takeIf { homeState.configured },
                        onQueryChange = viewModel::setQuery,
                        onLanguageChange = viewModel::setLanguage,
                        onUiLanguageChange = { language ->
                            if (language != uiLanguage) {
                                (context as? MainActivity)?.let { UiLanguagePreferences.apply(it, language) }
                            }
                        },
                        onSearch = { viewModel.search() },
                        onPlay = ::play,
                        onAdd = { addTrack = it },
                        onQueue = { queueTrack = it },
                        onOpen = context::openUrl,
                    )
                }
                AppSection.RADIO -> RadioBrowseScreen(
                    state = radioState,
                    savedStations = savedStations,
                    recentStations = recentStations,
                    onQueryChange = viewModel::setRadioQuery,
                    onSearch = viewModel::searchRadio,
                    onCountry = viewModel::selectRadioCountry,
                    onLanguage = viewModel::selectRadioLanguage,
                    onQuickFilter = viewModel::selectRadioQuickFilter,
                    onTag = viewModel::selectRadioTag,
                    onClearFilters = viewModel::clearRadioFilters,
                    onToggleSaved = viewModel::toggleSavedStation,
                    onClearRecent = viewModel::clearRecentStations,
                    onLoadMore = viewModel::loadMoreRadio,
                    onPlay = ::playStation,
                )
                AppSection.YOUTUBE -> YouTubeBrowseScreen(
                    state = youtubeState,
                    savedVideos = savedYouTubeVideos,
                    onRefreshSaved = viewModel::refreshStaleSavedYouTubeVideos,
                    configured = viewModel.youtubeConfigured,
                    onQueryChange = viewModel::setYouTubeQuery,
                    onLanguageChange = viewModel::setYouTubeLanguage,
                    onSearch = viewModel::searchYouTube,
                    onWatch = ::watchYouTube,
                    onToggleSaved = viewModel::toggleSavedYouTubeVideo,
                    onOpenUrl = context::openUrl,
                )
                AppSection.PODCASTS -> PodcastBrowseScreen(
                    state = podcastState,
                    subscriptions = podcastSubscriptions,
                    unplayedEpisodes = unplayedPodcastEpisodes,
                    onQueryChange = viewModel::setPodcastQuery,
                    onLibraryQueryChange = viewModel::setPodcastLibraryQuery,
                    onLanguageChange = viewModel::setPodcastLanguage,
                    onSearch = viewModel::searchPodcasts,
                    onAddFeed = viewModel::addPodcastFeed,
                    onSelectShow = viewModel::selectPodcast,
                    onBack = viewModel::closePodcast,
                    onRefresh = viewModel::refreshSelectedPodcast,
                    onToggleSubscribe = viewModel::togglePodcastSubscription,
                    onPlay = ::playPodcast,
                    onQueue = ::addPodcastToQueue,
                    onTogglePlayed = viewModel::togglePodcastPlayed,
                    onOpen = context::openUrl,
                )
                AppSection.LIBRARY -> Column {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                        HomeBanner(Modifier.clickable { showHomeMusic = true }) {
                            Column(Modifier.weight(1f)) {
                                Text("Home Music", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Text(if (homeState.configured) "Browse your albums" else "Connect to Navidrome",
                                    fontSize = 14.sp, color = Color(0xFFEBDFFF))
                            }
                            Icon(Icons.Rounded.LibraryMusic, null, Modifier.size(30.dp))
                        }
                    }
                    LibraryScreen(
                    artwork = homeViewModel.artwork,
                    playlists = playlists,
                    onCreate = { showCreatePlaylist = true },
                    onPlay = { tracks, index -> playMusicQueue(tracks, index) },
                    onPlayAll = { tracks -> playMusicQueue(tracks) },
                    onQueue = { queueTrack = it },
                    onRemove = viewModel::removeFromPlaylist,
                    onOpen = context::openUrl,
                    )
                }
            }
        }
      }

      currentStation?.takeIf { showRadioPlayer }?.let { station ->
          RadioPlayerScreen(
              station = station,
              saved = savedStations.any { it.id == station.id },
              isPlaying = isPlaying,
              isBuffering = isBuffering,
              error = playerError,
              onBack = { showRadioPlayer = false },
              onToggle = ::togglePlayback,
              onRetry = { retryStation(station) },
              onPrevious = { switchStation(-1) },
              onNext = { switchStation(1) },
              onToggleSaved = { viewModel.toggleSavedStation(station) },
              onHomepage = { context.openUrl(station.homepageUrl) },
          )
      }
      currentTrack?.takeIf { showMusicPlayer }?.let { track ->
          MusicPlayerScreen(
              track = track,
              artwork = homeViewModel.artwork,
              queue = musicQueue,
              currentIndex = musicQueueIndex,
              status = musicStatus,
              positionMs = positionMs,
              durationMs = durationMs,
              shuffleEnabled = shuffleEnabled,
              repeatMode = repeatMode,
              error = playerError,
              onBack = { showMusicPlayer = false },
              onToggle = ::togglePlayback,
              onSeek = { player?.seekTo(it) },
              onPrevious = { player?.seekToPreviousMediaItem() },
              onNext = { player?.seekToNextMediaItem() },
              onShuffle = ::toggleShuffle,
              onRepeat = ::cycleRepeatMode,
              onJumpTo = ::jumpToMusic,
              onMove = ::moveMusicQueueItem,
              onRemove = ::removeMusicQueueItem,
              onClear = ::clearMusicQueue,
          )
      }
      currentPodcast?.takeIf { showPodcastPlayer }?.let { episode ->
          PodcastPlayerScreen(
              episode = episode,
              queue = podcastQueue,
              currentIndex = podcastQueueIndex,
              isPlaying = isPlaying,
              isBuffering = isBuffering,
              positionMs = positionMs,
              durationMs = durationMs,
              playbackSpeed = playbackSpeed,
              sleepTimerEndAtMs = sleepTimerEndAtMs,
              error = playerError,
              onBack = { showPodcastPlayer = false },
              onToggle = ::togglePlayback,
              onSeek = { player?.seekTo(it) },
              onPrevious = { player?.seekToPreviousMediaItem() },
              onNext = { player?.seekToNextMediaItem() },
              onSpeed = ::setPodcastSpeed,
              onSleepTimer = ::setSleepTimer,
              onJumpTo = ::jumpToPodcast,
              onRemove = ::removePodcastFromQueue,
          )
      }
      currentYouTubeVideo?.let { video ->
          YouTubeWatchScreen(
              video = video,
              saved = savedYouTubeVideos.any { it.videoId == video.videoId },
              onBack = { currentYouTubeVideo = null },
              onToggleSaved = { viewModel.toggleSavedYouTubeVideo(video) },
              onOpenExternal = context::openYouTubeCustomTab,
          )
      }
    }

    addTrack?.takeUnless { showCreatePlaylist }?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlistNames = playlists.keys.toList(),
            onAdd = { name ->
                viewModel.addToPlaylist(name, track)
                addTrack = null
            },
            onCreate = { showCreatePlaylist = true },
            onDismiss = { addTrack = null },
        )
    }
    queueTrack?.let { track ->
        AddToQueueDialog(
            track = track,
            hasMusicQueue = musicQueue.isNotEmpty(),
            onSave = { queueTrack = null; addTrack = track },
            onPlayNext = {
                queueTrack = null
                enqueueMusicTrack(track, playNext = true)
            },
            onAddToEnd = {
                queueTrack = null
                enqueueMusicTrack(track, playNext = false)
            },
            onDismiss = { queueTrack = null },
        )
    }
    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onCreate = { name -> viewModel.createPlaylist(name, addTrack) },
            onDismiss = { showCreatePlaylist = false; addTrack = null },
        )
    }
}

@Composable
private fun DiscoverScreen(
    query: String,
    language: SearchLanguage,
    tracks: List<Track>,
    isLoading: Boolean,
    error: String?,
    jamendoConfigured: Boolean,
    uiLanguage: UiLanguage,
    kidsShortcut: (@Composable () -> Unit)?,
    onQueryChange: (String) -> Unit,
    onLanguageChange: (SearchLanguage) -> Unit,
    onUiLanguageChange: (UiLanguage) -> Unit,
    onSearch: () -> Unit,
    onPlay: (Track) -> Unit,
    onAdd: (Track) -> Unit,
    onQueue: (Track) -> Unit,
    onOpen: (String) -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "OpenGroove",
                    modifier = Modifier.weight(1f),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = uiLabel("Settings"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                "Music with a clear source.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                fontSize = 16.sp,
            )
        }
        if (kidsShortcut != null) item(key = "kids-shortcut") { kidsShortcut() }
        item {
            SearchField(query, onQueryChange, onSearch)
            Spacer(Modifier.height(10.dp))
            LanguageFilters(language, onLanguageChange)
        }
        item {
            Text("Search official platforms", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            ProviderLinks(query, language)
        }
        if (!jamendoConfigured) {
            item { CatalogNotice() }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (query.isBlank()) "Fresh finds" else "Licensed results",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("Wikimedia Commons + Jamendo • license shown per track", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                }
                if (isLoading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
        error?.let { message ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        if (message == "Search failed. Check your connection.") {
                            TextButton(onClick = onSearch, enabled = !isLoading) { Text("Retry") }
                        }
                    }
                }
            }
        }
        items(tracks, key = { it.id }) { track ->
            TrackCard(track, onPlay, onAdd, onQueue, onOpen)
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showSettings) {
        AppSettingsDialog(
            uiLanguage = uiLanguage,
            onUiLanguageChange = onUiLanguageChange,
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun AppSettingsDialog(
    uiLanguage: UiLanguage,
    onUiLanguageChange: (UiLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = null,
                            modifier = Modifier.padding(9.dp).size(20.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Language", fontWeight = FontWeight.Bold)
                        Text(
                            "App interface",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                }
                UiLanguageSelector(
                    selected = uiLanguage,
                    onSelected = onUiLanguageChange,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        placeholder = { Text("Song, artist, mood…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            FilledIconButton(onClick = onSearch) {
                Icon(Icons.Rounded.Search, contentDescription = uiLabel("Search"))
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    )
}

@Composable
private fun LanguageFilters(selected: SearchLanguage, onSelected: (SearchLanguage) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SearchLanguage.entries.take(2).forEach { language ->
                FilterChip(
                    selected = selected == language,
                    onClick = { onSelected(language) },
                    label = { Text(language.label) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SearchLanguage.entries.drop(2).forEach { language ->
                FilterChip(
                    selected = selected == language,
                    onClick = { onSelected(language) },
                    label = { Text(language.label) },
                )
            }
        }
    }
}

@Composable
private fun ProviderLinks(query: String, language: SearchLanguage) {
    val context = LocalContext.current
    val effectiveQuery = listOf(query.ifBlank { "music" }, language.searchHint)
        .filter(String::isNotBlank)
        .joinToString(" ")
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        ProviderButton("YouTube Music") {
            context.openUrl("https://music.youtube.com/search?q=${Uri.encode(effectiveQuery)}")
        }
        ProviderButton("YouTube") {
            context.openUrl("https://www.youtube.com/results?search_query=${Uri.encode(effectiveQuery)}")
        }
        ProviderButton("Spotify") {
            context.openUrl("https://open.spotify.com/search/${Uri.encode(effectiveQuery)}")
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        ProviderButton("QQ音乐") {
            context.openUrl("https://y.qq.com/n/ryqq/search?w=${Uri.encode(effectiveQuery)}&t=song")
        }
        ProviderButton("网易云音乐") {
            context.openUrl("https://music.163.com/#/search/m/?s=${Uri.encode(effectiveQuery)}&type=1")
        }
      }
    }
}

@Composable
private fun ProviderButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        MaterialText(label, maxLines = 1, fontSize = 11.sp)
        Spacer(Modifier.width(3.dp))
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, Modifier.size(13.dp))
    }
}

@Composable
private fun CatalogNotice() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(8.dp))
            Text(
                "Wikimedia Commons is active. Add your own Jamendo client ID to expand the open-music catalog.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun TrackCard(
    track: Track,
    onPlay: (Track) -> Unit,
    onAdd: (Track) -> Unit,
    onQueue: (Track) -> Unit,
    onOpen: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = "${track.title} artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                MaterialText(track.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MaterialText(
                    track.artist,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    MaterialText(
                        listOf(track.providerName, formatDuration(track.durationSeconds))
                            .filter(String::isNotBlank)
                            .joinToString(" • "),
                        color = MaterialTheme.colorScheme.secondary,
                        fontSize = 11.sp,
                    )
                }
                Row {
                    if (track.licenseUrl.isNotBlank()) {
                        Text(
                            "License",
                            modifier = Modifier.clickable { onOpen(track.licenseUrl) }.padding(vertical = 5.dp),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (track.providerName == "Home Music") {
                        Text("Personal streaming", fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Source",
                        modifier = Modifier.clickable { onOpen(track.sourceUrl) }.padding(vertical = 5.dp),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            IconButton(onClick = { onAdd(track) }) {
                Icon(Icons.Rounded.Add, contentDescription = uiLabel("Add to playlist"))
            }
            IconButton(onClick = { onQueue(track) }, enabled = track.isDirectPlaybackAllowed()) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = uiLabel("Track options"))
            }
            FilledIconButton(onClick = { onPlay(track) }) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play")
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    artwork: HomeArtwork?,
    playlists: Map<String, List<Track>>,
    onCreate: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onQueue: (Track) -> Unit,
    onRemove: (String, String) -> Unit,
    onOpen: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your playlists", fontSize = 30.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    Text("Saved only on this device", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                }
                FilledIconButton(onClick = onCreate) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create playlist")
                }
            }
        }
        if (playlists.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(8.dp))
                        Text("Start your first playlist", fontWeight = FontWeight.Bold)
                        Text("Create one, then add any licensed track you discover.", fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onCreate) { Text("Create playlist") }
                    }
                }
            }
        }
        playlists.forEach { (name, tracks) ->
            item(key = "header:$name") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        MaterialText(name, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("${tracks.size} ${if (tracks.size == 1) "track" else "tracks"}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                    }
                    Button(onClick = { onPlayAll(tracks) }, enabled = tracks.any(Track::isDirectPlaybackAllowed)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(5.dp))
                        Text("Play all")
                    }
                }
            }
            if (tracks.isEmpty()) {
                item(key = "empty:$name") {
                    Text("No tracks yet", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            }
            items(tracks, key = { "$name:${it.id}" }) { track ->
                val index = tracks.indexOf(track)
                PlaylistTrackRow(
                    artwork = artwork,
                    track = track,
                    onPlay = { onPlay(tracks, index) },
                    onQueue = { onQueue(track) },
                    onRemove = { onRemove(name, track.id) },
                    onOpen = { onOpen(track.sourceUrl) },
                )
            }
            item(key = "divider:$name") { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
        }
    }
}

@Composable
private fun PlaylistTrackRow(
    artwork: HomeArtwork?,
    track: Track,
    onPlay: () -> Unit,
    onQueue: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onPlay).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val thumb = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
        if (track.playbackMode == PlaybackMode.HOME_LIBRARY) {
            HomeCover(artwork, track.artworkUrl, thumb, allowNetwork = false)
        } else {
            AsyncImage(model = track.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = thumb)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            MaterialText(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            MaterialText(track.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f))
        }
        IconButton(onClick = onQueue, enabled = track.isDirectPlaybackAllowed()) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = uiLabel("Track options"))
        }
        if (track.sourceUrl.isNotBlank()) {
            IconButton(onClick = onOpen) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = uiLabel("Open source")) }
        }
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Delete, contentDescription = "Remove") }
    }
}

@Composable
private fun AddToPlaylistDialog(
    track: Track,
    playlistNames: List<String>,
    onAdd: (String) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add “${track.title}”") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (playlistNames.isEmpty()) Text("Create a playlist first.")
                playlistNames.forEach { name ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onAdd(name) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                    ) {
                        MaterialText(name, Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCreate) { Text("New playlist") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddToQueueDialog(
    track: Track,
    hasMusicQueue: Boolean,
    onSave: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToEnd: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { MaterialText(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                if (track.playbackMode == PlaybackMode.HOME_LIBRARY) {
                    Text("Home Music • Personal streaming", fontSize = 13.sp)
                }
                TextButton(onClick = onPlayNext, modifier = Modifier.fillMaxWidth()) {
                    Text(if (hasMusicQueue) "Play next" else "Play now")
                }
                if (hasMusicQueue) TextButton(onClick = onAddToEnd, modifier = Modifier.fillMaxWidth()) {
                    Text("Add to end")
                }
                TextButton(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Add to playlist") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CreatePlaylistDialog(onCreate: suspend (String) -> Boolean, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("New playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 50) name = it; error = null },
                label = { Text("Playlist name") },
                enabled = !saving, isError = error != null,
                supportingText = { error?.let { Text(it) } },
                singleLine = true,
            )
        },
        confirmButton = {
            Button(enabled = name.isNotBlank() && !saving, onClick = {
                saving = true
                scope.launch {
                    try {
                        if (onCreate(name)) onDismiss() else error = "This playlist name is already taken."
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = "Could not save the playlist. Try again."
                    } finally {
                        saving = false
                    }
                }
            }) { Text("Create") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun Context.openUrl(url: String) {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        // No browser or provider app is installed; leave the current screen intact.
    }
}

private fun Context.openYouTubeCustomTab(url: String) {
    val uri = Uri.parse(url)
    val allowedHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be")
    if (uri.scheme != "https" || uri.host?.lowercase() !in allowedHosts) return
    val customTab = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setUrlBarHidingEnabled(false)
        .build()
    CustomTabsClient.getPackageName(this, null)?.let(customTab.intent::setPackage)
    try {
        customTab.launchUrl(this, uri)
    } catch (_: ActivityNotFoundException) {
        openUrl(url)
    }
}

private fun formatDuration(seconds: Int): String =
    if (seconds <= 0) "" else "%d:%02d".format(seconds / 60, seconds % 60)
