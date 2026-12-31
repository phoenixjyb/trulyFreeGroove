package com.trulyfreemusic.opengroove.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.Text as ContentText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trulyfreemusic.opengroove.R
import com.trulyfreemusic.opengroove.localization.LocalizedText as Text
import com.trulyfreemusic.opengroove.localization.uiLabel
import com.trulyfreemusic.opengroove.model.Track

private val cardShape = RoundedCornerShape(18.dp)

@Composable
internal fun HomeMusicScreen(
    state: HomeMusicState,
    artwork: HomeArtwork?,
    currentTrack: Track?,
    onBack: () -> Unit,
    onConnect: (String, String, String) -> Unit,
    onDisconnect: () -> Unit,
    onBrowse: () -> Unit,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onAlbum: (HomeAlbum) -> Unit,
    onMore: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onQueue: (Track) -> Unit,
    kidsShortcut: @Composable () -> Unit,
) {
    var account by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, uiLabel("Back"))
            }
            Text("Home Music", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (state.configured) IconButton(onClick = { account = true }) {
                Icon(Icons.Rounded.AccountCircle, uiLabel("Account"), tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (!state.configured) {
            ConnectForm(state, onConnect)
            return@Column
        }
        if (account) AlertDialog(
            onDismissRequest = { account = false },
            icon = { Icon(Icons.Rounded.AccountCircle, null) },
            title = { Text("Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContentText(state.username, fontWeight = FontWeight.Bold)
                    ContentText(state.server, fontSize = 13.sp)
                    Text("Disconnecting removes this login and clears any queue containing Home Music.")
                }
            },
            confirmButton = { TextButton(onClick = { account = false; onDisconnect() }) { Text("Disconnect") } },
            dismissButton = { TextButton(onClick = { account = false }) { Text("Cancel") } },
        )
        val focus = LocalFocusManager.current
        val libraryGrid = rememberLazyGridState()
        val detailGrid = rememberLazyGridState()
        val album = state.selectedAlbum
        val search = { focus.clearFocus(); onSearch() }
        if (album == null) {
            OutlinedTextField(
                value = state.query, onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                placeholder = { Text("Songs, artists, albums", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                shape = RoundedCornerShape(28.dp),
                leadingIcon = { IconButton(onClick = search, enabled = !state.loading) {
                    Icon(Icons.Rounded.Search, uiLabel("Search"))
                } },
                trailingIcon = {
                    if (state.query.isNotEmpty() || state.searching) IconButton(onClick = {
                        onQuery("")
                        if (state.searching) onBrowse()
                    }) { Icon(Icons.Rounded.Close, uiLabel("Clear search")) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
            )
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
        state.error?.let { error ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
        LaunchedEffect(album?.id) { if (album != null) detailGrid.scrollToItem(0) }
        LaunchedEffect(state.submittedSearch) { libraryGrid.scrollToItem(0) }
        val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(145.dp),
            state = if (album == null) libraryGrid else detailGrid,
            contentPadding = PaddingValues(18.dp, 14.dp, 18.dp, 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val featured = if (album == null && !state.searching) state.albums.firstOrNull() else null
            if (album == null && !state.searching) item(key = "kids-shortcut", span = full) { kidsShortcut() }
            if (featured != null) item(span = full) {
                HomeBanner(Modifier.clickable(enabled = !state.loading) { onAlbum(featured) }) {
                    AlbumIntro(featured, artwork, "Featured album")
                }
            }
            if (album != null) item(span = full) {
                HomeBanner { AlbumIntro(album, artwork, "Album") }
            }
            if (state.songs.isNotEmpty()) {
                item(span = full) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${state.songs.size} tracks", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Button(onClick = { onPlay(state.songs, 0) }) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play all")
                        }
                    }
                }
                itemsIndexed(state.songs, key = { _, song -> "song:${song.id}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, song ->
                    HomeTrackRow(song, index, song.id == currentTrack?.id, album == null, artwork,
                        onPlay = { onPlay(state.songs, index) }, onQueue = { onQueue(song) })
                }
            }
            if (album == null && state.albums.isNotEmpty()) {
                item(span = full) { Text("Albums", fontSize = 21.sp, fontWeight = FontWeight.Bold) }
                items(state.albums, key = { "album:${it.id}" }) { record ->
                    Column(Modifier.clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !state.loading) { focus.clearFocus(); onAlbum(record) }) {
                        HomeCover(artwork, record.artwork, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.height(8.dp))
                        ContentText(record.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        ContentText(record.artist, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            state.emptyMessage?.let { message ->
                item(span = full) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.LibraryMusic, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(message, Modifier.padding(vertical = 14.dp))
                        if (album == null && !state.searching) OutlinedButton(onClick = onBrowse) { Text("Refresh") }
                    }
                }
            }
            if (state.canLoadMore && album == null) item(span = full) {
                OutlinedButton(onClick = onMore, enabled = !state.loading) { Text("Load more") }
            }
        }
    }
}

@Composable
internal fun HomeTrackRow(
    song: Track,
    index: Int,
    active: Boolean,
    showCover: Boolean,
    artwork: HomeArtwork?,
    onPlay: () -> Unit,
    onQueue: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = .12f) else Color.Transparent)
        .clickable(onClick = onPlay).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (showCover) {
            HomeCover(artwork, song.artworkUrl, Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(10.dp))
        } else Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            if (active) Icon(Icons.Rounded.GraphicEq, uiLabel("Current track"), tint = MaterialTheme.colorScheme.primary)
            else ContentText("${index + 1}", fontSize = 13.sp)
        }
        Column(Modifier.weight(1f)) {
            ContentText(song.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ContentText(listOf(song.artist, song.album).filter(String::isNotBlank).joinToString(" · "),
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (song.durationSeconds > 0) ContentText(
            "${song.durationSeconds / 60}:${(song.durationSeconds % 60).toString().padStart(2, '0')}",
            fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
        IconButton(onClick = onQueue) {
            Icon(Icons.Rounded.MoreHoriz, uiLabel("Track options"))
        }
    }
}

@Composable
internal fun HomeBanner(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().clip(cardShape).then(modifier)) {
        Image(painterResource(R.drawable.home_landscape), null,
            Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xED1E1034), Color(0x40261746)))))
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}

@Composable
private fun RowScope.AlbumIntro(album: HomeAlbum, artwork: HomeArtwork?, label: String) {
    Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Color(0xFFE7DAFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        ContentText(album.title, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        ContentText(album.artist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${album.songCount} tracks", fontSize = 12.sp)
    }
    HomeCover(artwork, album.artwork, Modifier.size(94.dp).clip(RoundedCornerShape(12.dp)))
}

@Composable
private fun ConnectForm(state: HomeMusicState, onConnect: (String, String, String) -> Unit) {
    var server by remember { mutableStateOf(state.server) }
    var username by remember { mutableStateOf(state.username) }
    var password by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val ready = !state.loading && server.isNotBlank() && username.isNotBlank() && password.isNotEmpty()
    val submit = { if (ready) { focus.clearFocus(); onConnect(server, username, password) } }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            HomeBanner {
                Column(Modifier.fillMaxWidth(.8f)) {
                    ContentText("Navidrome", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("Listen over home Wi-Fi or HTTPS.", Modifier.padding(top = 5.dp), fontSize = 14.sp)
                }
            }
        }
        item {
            OutlinedTextField(server, { server = it }, label = { Text("Server URL") },
                placeholder = { ContentText("https://music.example.org") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(), enabled = !state.loading)
        }
        item {
            OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(), enabled = !state.loading)
        }
        item {
            OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(), enabled = !state.loading)
        }
        state.error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        item {
            Button(onClick = submit, enabled = ready, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text("Connect")
            }
        }
        item {
            Text("Use HTTPS with a valid certificate for DNS hostnames. HTTP is limited to private LAN IPv4 addresses.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
