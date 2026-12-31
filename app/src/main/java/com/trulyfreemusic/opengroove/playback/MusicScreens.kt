package com.trulyfreemusic.opengroove.playback

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import com.trulyfreemusic.opengroove.home.HomeArtwork
import com.trulyfreemusic.opengroove.home.HomeCover
import com.trulyfreemusic.opengroove.localization.uiLabel
import com.trulyfreemusic.opengroove.model.PlaybackMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as MaterialText
import com.trulyfreemusic.opengroove.localization.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.trulyfreemusic.opengroove.localization.UiLanguage
import com.trulyfreemusic.opengroove.localization.localizeUiText
import com.trulyfreemusic.opengroove.model.Track

enum class MusicPlaybackStatus(val label: String, val action: String) {
    PLAYING("Now playing", "Pause"),
    BUFFERING("Buffering…", "Pause"),
    PAUSED("Paused", "Play"),
    FAILED("Playback failed", "Retry"),
    ENDED("Playback ended", "Replay"),
}

@Composable
private fun MusicPlaybackButton(status: MusicPlaybackStatus, size: Dp, onToggle: () -> Unit) {
    val buffering = status == MusicPlaybackStatus.BUFFERING
    val icon = when (status) {
        MusicPlaybackStatus.PLAYING, MusicPlaybackStatus.BUFFERING -> Icons.Rounded.Pause
        MusicPlaybackStatus.PAUSED -> Icons.Rounded.PlayArrow
        MusicPlaybackStatus.FAILED, MusicPlaybackStatus.ENDED -> Icons.Rounded.Replay
    }
    FilledIconButton(onClick = onToggle, modifier = Modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) {
            if (buffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(size * 0.75f),
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
            }
            val language = UiLanguage.fromLocale(LocalConfiguration.current.locales[0])
            Icon(
                icon,
                contentDescription = localizeUiText(status.action, language),
                modifier = Modifier.size(size * if (buffering) 0.4f else 0.56f),
            )
        }
    }
}

@Composable
private fun MusicArt(track: Track, artwork: HomeArtwork?, size: Dp, radius: Dp, allowNetwork: Boolean = true) {
    val modifier = Modifier.size(size).clip(RoundedCornerShape(radius))
    if (track.playbackMode == PlaybackMode.HOME_LIBRARY || track.artworkUrl.isBlank()) {
        HomeCover(artwork, track.artworkUrl, modifier, allowNetwork)
    } else {
        AsyncImage(model = track.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

@Composable
internal fun MusicMiniPlayer(
    artwork: HomeArtwork?,
    track: Track,
    status: MusicPlaybackStatus,
    positionMs: Long,
    durationMs: Long,
    queueSize: Int,
    onOpen: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggle: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 8.dp,
    ) {
        Column {
            Slider(
                value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L)).toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                enabled = durationMs > 0L,
                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.fillMaxWidth().height(20.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicArt(track, artwork, 52.dp, 10.dp, allowNetwork = status == MusicPlaybackStatus.PLAYING)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    MaterialText(track.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(status.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = if (status == MusicPlaybackStatus.FAILED) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    MaterialText(
                        if (queueSize > 1) listOf(track.artist, uiLabel("$queueSize in queue")).filter(String::isNotBlank).joinToString(" · ") else track.artist,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPrevious, enabled = queueSize > 1) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = uiLabel("Previous track"))
                }
                MusicPlaybackButton(status, 48.dp, onToggle)
                IconButton(onClick = onNext, enabled = queueSize > 1) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = uiLabel("Next track"))
                }
            }
        }
    }
}

@Composable
internal fun MusicPlayerScreen(
    artwork: HomeArtwork?,
    track: Track,
    queue: List<Track>,
    currentIndex: Int,
    status: MusicPlaybackStatus,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    error: String?,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = .15f),
                    MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
            ).statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = uiLabel("Back to music"))
                    }
                    Text(status.label, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val coverSize = (LocalConfiguration.current.screenWidthDp * .60f).coerceIn(166f, 294f).dp
                    MusicArt(track, artwork, coverSize, 20.dp)
                    Spacer(Modifier.height(16.dp))
                    MaterialText(track.title, fontSize = 25.sp, lineHeight = 30.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    MaterialText(track.artist, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (track.album.isNotBlank()) {
                        MaterialText(track.album, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (track.providerName == "Home Music") {
                        Text("Home Music • Personal streaming", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Slider(
                        value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L)).toFloat(),
                        onValueChange = { onSeek(it.toLong()) },
                        enabled = durationMs > 0L,
                        valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                    )
                    Row(Modifier.fillMaxWidth()) {
                        Text(formatMusicDuration(positionMs), fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Text(if (durationMs > 0L) formatMusicDuration(durationMs) else "–:––", fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onShuffle, enabled = queue.size > 1) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = if (shuffleEnabled) uiLabel("Turn shuffle off") else uiLabel("Turn shuffle on"),
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onPrevious, enabled = queue.size > 1) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = uiLabel("Previous track"), Modifier.size(34.dp))
                        }
                        MusicPlaybackButton(status, 64.dp, onToggle)
                        IconButton(onClick = onNext, enabled = queue.size > 1) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = uiLabel("Next track"), Modifier.size(34.dp))
                        }
                        IconButton(onClick = onRepeat) {
                            Icon(
                                if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = when (repeatMode) {
                                    Player.REPEAT_MODE_ONE -> uiLabel("Repeat one")
                                    Player.REPEAT_MODE_ALL -> uiLabel("Repeat all")
                                    else -> uiLabel("Repeat off")
                                },
                                tint = if (repeatMode == Player.REPEAT_MODE_OFF) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(7.dp))
                    Text("Queue", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("${queue.size}", color = MaterialTheme.colorScheme.secondary)
                }
            }
            itemsIndexed(queue, key = { index, queued -> "$index:${queued.providerName}:${queued.id}" }) { index, queued ->
                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onJumpTo(index) },
                    color = if (index == currentIndex) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                            if (index == currentIndex) {
                                Icon(Icons.Rounded.Album, contentDescription = uiLabel("Current track"), Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
                            } else {
                                Text("${index + 1}", fontSize = 12.sp)
                            }
                        }
                        MusicArt(queued, artwork, 46.dp, 9.dp)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            MaterialText(queued.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            MaterialText(queued.artist, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Row {
                            IconButton(onClick = { onMove(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = uiLabel("Move up"))
                            }
                            IconButton(onClick = { onMove(index, index + 1) }, enabled = index < queue.lastIndex, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = uiLabel("Move down"))
                            }
                        }
                        IconButton(onClick = { onRemove(index) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = uiLabel("Remove from queue"))
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear queue")
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

private fun formatMusicDuration(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
