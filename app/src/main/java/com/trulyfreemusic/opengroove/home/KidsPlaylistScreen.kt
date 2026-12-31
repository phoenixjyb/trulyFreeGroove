package com.trulyfreemusic.opengroove.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trulyfreemusic.opengroove.R
import com.trulyfreemusic.opengroove.localization.LocalizedText as Text
import com.trulyfreemusic.opengroove.localization.uiLabel
import com.trulyfreemusic.opengroove.model.Track

private val kidsCardShape = RoundedCornerShape(22.dp)
private val kidsCardBorder = Color(0xFF33726D)
private val kidsCardBackground = Brush.horizontalGradient(listOf(Color(0xFF10353B), Color(0xFF0D282D)))
private val kidsGold = Color(0xFFFFD47C)
private val kidsInk = Color(0xFF182D2B)
private val kidsWhite = Color(0xFFFFF3D6)
private val kidsMint = Color(0xFFC0DDD5)

@Composable
internal fun KidsPlaylistShortcut(
    state: KidsPlaylistState,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onCancel: () -> Unit,
) {
    val openLabel = uiLabel("Open Kids playlist")
    val playLabel = uiLabel(if (state.loading) "Cancel loading Kids playlist" else "Play Kids playlist")
    Column {
        Row(
            Modifier.fillMaxWidth().clip(kidsCardShape).background(kidsCardBackground)
                .border(1.dp, kidsCardBorder, kidsCardShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KidsCover(Modifier.size(92.dp))
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(KIDS_PLAYLIST_NAME, color = kidsWhite, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("Home Music playlist", color = kidsMint, fontSize = 13.sp, lineHeight = 17.sp)
                }
            }
            FilledIconButton(
                onClick = if (state.loading) onCancel else onPlay,
                modifier = Modifier.padding(end = 12.dp).size(52.dp).semantics { contentDescription = playLabel },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = kidsGold, contentColor = kidsInk),
            ) {
                if (state.loading) CircularProgressIndicator(Modifier.size(24.dp), color = kidsInk, strokeWidth = 2.dp)
                else Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp))
            }
        }
        state.error?.let { error ->
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                TextButton(onClick = onPlay) { Text("Retry") }
            }
        }
    }
}

@Composable
internal fun KidsPlaylistScreen(
    state: KidsPlaylistState,
    activeIndex: Int,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onWatch: (Int) -> Unit,
    onQueue: (Track) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, uiLabel("Back")) }
            Text(KIDS_PLAYLIST_NAME, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            contentPadding = PaddingValues(18.dp, 8.dp, 18.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(kidsCardShape).background(kidsCardBackground)
                        .border(1.dp, kidsCardBorder, kidsCardShape).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    KidsCover(Modifier.size(112.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Home Music playlist", color = kidsWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        if (state.tracks.isNotEmpty()) {
                            val unit = if (state.tracks.size == 1) "track" else "tracks"
                            Text("${state.tracks.size} $unit", color = kidsMint, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { onPlay(state.tracks, 0) },
                                colors = ButtonDefaults.buttonColors(containerColor = kidsGold, contentColor = kidsInk),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play all")
                            }
                        }
                    }
                }
            }
            if (state.loading) item {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Loading Kids playlist…")
                }
            }
            state.error?.let { error ->
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                }
            }
            itemsIndexed(state.tracks, key = { index, track -> "$index:${track.id}" }) { index, track ->
                Column {
                    HomeTrackRow(
                        song = track,
                        index = index,
                        active = index == activeIndex,
                        showCover = false,
                        artwork = null,
                        onPlay = { onPlay(state.tracks, index) },
                        onQueue = { onQueue(track) },
                    )
                    if (track.id in state.watchableTracks) {
                        Row(
                            Modifier.padding(start = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onWatch(index) },
                                colors = ButtonDefaults.buttonColors(containerColor = kidsGold, contentColor = kidsInk),
                            ) {
                                Icon(Icons.Rounded.SmartDisplay, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Watch")
                            }
                            TextButton(onClick = { onPlay(state.tracks, index) }) { Text("Listen") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KidsCover(modifier: Modifier) {
    Image(painterResource(R.drawable.kids_cover), contentDescription = null, modifier.clip(RoundedCornerShape(12.dp)))
}
