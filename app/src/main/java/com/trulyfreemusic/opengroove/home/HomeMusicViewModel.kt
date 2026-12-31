package com.trulyfreemusic.opengroove.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trulyfreemusic.opengroove.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeMusicState(
    val configured: Boolean = false,
    val visited: Boolean = false,
    val server: String = homeMusicServers.current,
    val username: String = "",
    val albums: List<HomeAlbum> = emptyList(),
    val songs: List<Track> = emptyList(),
    val selectedAlbum: HomeAlbum? = null,
    val query: String = "",
    val submittedSearch: String = "",
    val searching: Boolean = false,
    val loading: Boolean = false,
    val canLoadMore: Boolean = false,
    val error: String? = null,
)

internal val HomeMusicState.needsInitialBrowse get() = configured && !visited && !loading

internal val HomeMusicState.emptyMessage: String?
    get() = when {
        !configured || !visited || loading || error != null || songs.isNotEmpty() -> null
        selectedAlbum != null -> "No playable tracks in this album."
        albums.isNotEmpty() -> null
        searching -> "No matches. Try a different title or artist."
        else -> "No music found. Check the server library and scan status."
    }

class HomeMusicViewModel(application: Application) : AndroidViewModel(application) {
    private val store = HomeMusicStore(application)
    private var client: HomeMusicClient? = null
    internal var artwork: HomeArtwork? = null
        private set
    private var albumParent: HomeMusicState? = null
    private var searchParent: Pair<HomeMusicState, Int>? = null
    private var retryAction: (() -> Unit)? = null
    private var job: Job? = null
    private var activeQuery = ""
    private var albumOffset = 0
    private var songOffset = 0
    private var albumMore = false
    private var songMore = false
    private val mutableState = MutableStateFlow(HomeMusicState())
    val state = mutableState.asStateFlow()

    init {
        store.load()?.let { config ->
            client = HomeMusicClient(config).also { artwork = HomeArtwork(it) }
            mutableState.value = HomeMusicState(configured = true, server = config.server, username = config.username)
        }
    }

    fun onVisit() {
        if (state.value.needsInitialBrowse) browse()
    }

    fun retry() { retryAction?.invoke() }

    fun backToList() {
        job?.cancel()
        mutableState.value = albumParent ?: return
        albumParent = null
        retryAction = null
    }

    fun connect(server: String, username: String, password: String) {
        val config = runCatching { HomeMusicConfig(server, username.trim(), password) }.getOrNull()
        if (config == null) {
            mutableState.value = mutableState.value.copy(error = "Use a private LAN IPv4 address with HTTP, or a valid DNS hostname with HTTPS.")
            return
        }
        runRequest {
            val candidate = HomeMusicClient(config)
            val albums = withContext(Dispatchers.IO) { candidate.ping(); candidate.albums() }
            // Commit on the main thread so Disconnect cannot interleave a late credential save.
            store.save(config)
            client = candidate
            artwork = HomeArtwork(candidate)
            albumParent = null
            searchParent = null
            albumOffset = albums.size
            mutableState.value = HomeMusicState(configured = true, visited = true, server = config.server, username = config.username,
                albums = albums, canLoadMore = albums.size == HomeMusicClient.PAGE_SIZE)
        }
    }

    fun disconnect() {
        job?.cancel()
        client = null
        artwork = null
        albumParent = null
        searchParent = null
        retryAction = null
        activeQuery = ""
        store.clear()
        mutableState.value = HomeMusicState()
    }
    fun setQuery(query: String) { mutableState.value = mutableState.value.copy(query = query) }
    fun returnToAlbums() {
        // Back and Clear work even when the server is offline. Restore the raw paging
        // offset too, since deduplication can reduce the number of visible albums.
        val (parent, offset) = searchParent ?: return browse()
        job?.cancel()
        searchParent = null
        albumParent = null
        retryAction = null
        albumOffset = offset
        activeQuery = ""
        mutableState.value = parent
    }

    private fun browse() {
        val api = client ?: return
        mutableState.value = state.value.copy(visited = true)
        runRequest(::browse) {
            val albums = withContext(Dispatchers.IO) { api.albums() }
            albumOffset = albums.size
            albumParent = null
            activeQuery = ""
            mutableState.value = mutableState.value.copy(albums = albums, songs = emptyList(), selectedAlbum = null,
                searching = false, submittedSearch = "", query = "", loading = false, canLoadMore = albums.size == HomeMusicClient.PAGE_SIZE)
        }
    }
    fun openAlbum(album: HomeAlbum) {
        val api = client ?: return
        val parent = state.value.copy(error = null, loading = false)
        runRequest({ openAlbum(album) }) {
            val songs = withContext(Dispatchers.IO) { api.album(album.id) }
            albumParent = parent
            mutableState.value = parent.copy(selectedAlbum = album, songs = songs, canLoadMore = false)
        }
    }
    fun search() {
        val api = client ?: return
        val query = mutableState.value.query.trim()
        if (query.isEmpty()) { returnToAlbums(); return }
        runRequest(::search) {
            val results = withContext(Dispatchers.IO) { api.search(query) }
            if (!state.value.searching) {
                searchParent = state.value.copy(loading = false, query = "", error = null) to albumOffset
            }
            activeQuery = query
            albumOffset = results.albums.size
            songOffset = results.songs.size
            albumMore = albumOffset == HomeMusicClient.PAGE_SIZE
            songMore = songOffset == HomeMusicClient.PAGE_SIZE
            mutableState.value = mutableState.value.copy(albums = results.albums, songs = results.songs, selectedAlbum = null,
                searching = true, submittedSearch = query, query = query, loading = false, canLoadMore = albumMore || songMore)
        }
    }
    fun loadMore() {
        val api = client ?: return
        val previous = mutableState.value
        if (previous.loading || !previous.canLoadMore) return
        runRequest(::loadMore) {
            if (previous.searching) {
                val result = withContext(Dispatchers.IO) { api.search(activeQuery, albumOffset, songOffset) }
                val albums = if (albumMore) result.albums else emptyList()
                val songs = if (songMore) result.songs else emptyList()
                albumOffset += albums.size; songOffset += songs.size
                albumMore = albumMore && albums.size == HomeMusicClient.PAGE_SIZE
                songMore = songMore && songs.size == HomeMusicClient.PAGE_SIZE
                mutableState.value = previous.copy(albums = (previous.albums + albums).distinctBy { it.id },
                    songs = (previous.songs + songs).distinctBy { it.id }, loading = false, error = null, canLoadMore = albumMore || songMore)
            } else {
                val albums = withContext(Dispatchers.IO) { api.albums(albumOffset) }
                albumOffset += albums.size
                mutableState.value = previous.copy(albums = (previous.albums + albums).distinctBy { it.id }, loading = false,
                    error = null, canLoadMore = albums.size == HomeMusicClient.PAGE_SIZE)
            }
        }
    }
    private fun runRequest(retry: (() -> Unit)? = null, action: suspend () -> Unit) {
        retryAction = retry
        job?.cancel()
        mutableState.value = mutableState.value.copy(loading = true, error = null)
        job = viewModelScope.launch {
            try { action() }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                mutableState.value = mutableState.value.copy(loading = false, error = (error as? HomeMusicException)?.uiMessage
                    ?: HOME_UNAVAILABLE)
            }
        }
    }
}
