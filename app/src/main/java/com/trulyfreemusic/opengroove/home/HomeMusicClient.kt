package com.trulyfreemusic.opengroove.home

import com.trulyfreemusic.opengroove.BuildConfig
import com.trulyfreemusic.opengroove.model.PlaybackMode
import com.trulyfreemusic.opengroove.model.Track
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.net.URLDecoder
import java.net.IDN
import java.security.MessageDigest
import java.security.SecureRandom

internal class HomeMusicServers(val current: String, previous: String) {
    val former = previous.takeIf { it.isNotEmpty() && current.isNotEmpty() && it != current }
}

internal val homeMusicServers = HomeMusicServers(
    BuildConfig.HOME_MUSIC_DEFAULT_SERVER,
    BuildConfig.HOME_MUSIC_PREVIOUS_SERVER,
)

/** Credentials never belong in Track, artwork, queue persistence, logs or exception messages. */
class HomeMusicConfig internal constructor(
    server: String,
    val username: String,
    val password: String,
    private val servers: HomeMusicServers = homeMusicServers,
) {
    val server: String = normalizeHomeServer(server)
    val accountKey: String = keyFor(this.server)
    init { require(username.isNotBlank() && password.isNotEmpty()) }
    override fun toString() = "HomeMusicConfig(redacted)"

    private fun keyFor(origin: String) = digest("SHA-256", "$origin\n$username").take(32)

    // Existing queues and playlists identify this same library by its former hostname.
    internal fun ownsReference(key: String?) = key == accountKey ||
        (server == servers.current && servers.former != null && key == keyFor(servers.former))

    companion object {
        internal fun fromSaved(
            server: String, username: String, password: String,
            servers: HomeMusicServers = homeMusicServers,
        ): HomeMusicConfig {
            val current = if (server == servers.former) servers.current else server
            return HomeMusicConfig(current, username, password, servers)
        }
    }
}

internal fun normalizeHomeServer(value: String): String {
    val uri = URI(value.trim().trimEnd('/'))
    val scheme = uri.scheme?.lowercase()
    require(scheme in setOf("http", "https") && uri.rawUserInfo == null && uri.rawQuery == null && uri.fragment == null)
    val host = uri.host?.let { IDN.toASCII(it, IDN.USE_STD3_ASCII_RULES).lowercase() }
        ?: throw IllegalArgumentException("Invalid Home Music server host")
    val parts = host.split('.')
    val isIpv4 = parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 && it == it.toIntOrNull().toString() }
    if (isIpv4) {
        val n = parts.map(String::toInt)
        require(n[0] == 10 || n[0] == 127 || n[0] == 192 && n[1] == 168 || n[0] == 172 && n[1] in 16..31)
    } else {
        require(scheme == "https") { "DNS Home Music servers require HTTPS" }
        require(!host.matches(Regex("[0-9.]+")) && host.length <= 253 && parts.size >= 2 && parts.all { label ->
            label.length in 1..63 && label.first().isLetterOrDigit() && label.last().isLetterOrDigit() &&
                label.all { it.isLetterOrDigit() || it == '-' }
        })
    }
    require(uri.port == -1 || uri.port in 1..65535)
    val path = uri.rawPath.orEmpty()
    require(!path.contains('%') && !path.contains('\\') && path.split('/').none { it == "." || it == ".." })
    return "$scheme://$host${if (uri.port == -1) "" else ":${uri.port}"}${path.trimEnd('/')}"
}

internal fun digest(algorithm: String, value: String): String = MessageDigest.getInstance(algorithm)
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
internal fun encodeHome(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

internal const val HOME_UNAVAILABLE = "Could not reach Home Music. Check your connection and server address."
internal const val KIDS_PLAYLIST_NAME = "Kids"
internal const val KIDS_PLAYLIST_MISSING = "No Kids playlist was found for this account."
internal const val KIDS_PLAYLIST_AMBIGUOUS = "More than one Kids playlist matches this account."
internal const val KIDS_PLAYLIST_EMPTY = "This Kids playlist has no playable songs."

class HomeMusicException(val uiMessage: String) : IOException(uiMessage)

data class HomeAlbum(val id: String, val title: String, val artist: String, val songCount: Int, val artwork: String = "", val year: Int = 0)
data class HomeSearchResult(val albums: List<HomeAlbum>, val songs: List<Track>)

class HomeMusicClient(
    val config: HomeMusicConfig,
    private val transport: (String) -> String = ::readHomeJson,
) {
    fun url(endpoint: String, parameters: Map<String, String> = emptyMap(), salt: String = randomSalt()): String {
        require(endpoint in setOf("ping", "getAlbumList2", "getAlbum", "search3", "getPlaylists", "getPlaylist", "stream", "getCoverArt"))
        val auth = linkedMapOf(
            "u" to config.username, "t" to digest("MD5", config.password + salt), "s" to salt,
            "v" to "1.16.1", "c" to "OpenGroove", "f" to "json",
        )
        require(parameters.keys.none { it in auth })
        auth.putAll(parameters)
        return "${config.server}/rest/$endpoint.view?" + auth.entries.joinToString("&") { (k, v) -> "${encodeHome(k)}=${encodeHome(v)}" }
    }

    fun ping() { request("ping") }
    fun albums(offset: Int = 0): List<HomeAlbum> = request("getAlbumList2", mapOf(
        "type" to "alphabeticalByName", "size" to PAGE_SIZE.toString(), "offset" to offset.toString(),
    )).optJSONObject("albumList2")?.albums("album").orEmpty()

    fun album(id: String): List<Track> = request("getAlbum", mapOf("id" to id))
        .optJSONObject("album")?.let { album ->
            val fallback = album.coverReference()
            album.songs("song").map { if (it.artworkUrl.isEmpty()) it.copy(artworkUrl = fallback) else it }
        }.orEmpty()

    fun search(query: String, albumOffset: Int = 0, songOffset: Int = 0): HomeSearchResult {
        val result = request("search3", mapOf(
            "query" to query, "artistCount" to "0", "albumCount" to PAGE_SIZE.toString(),
            "songCount" to PAGE_SIZE.toString(), "albumOffset" to albumOffset.toString(), "songOffset" to songOffset.toString(),
        )).optJSONObject("searchResult3") ?: JSONObject()
        return HomeSearchResult(result.albums("album"), result.songs("song"))
    }

    internal fun kidsPlaylistId(): String {
        val array = request("getPlaylists").optJSONObject("playlists")?.optJSONArray("playlist")
        val matches = buildList {
            if (array != null) {
                for (index in 0 until array.length()) {
                    val playlist = array.optJSONObject(index) ?: continue
                    if (!playlist.optString("name").equals(KIDS_PLAYLIST_NAME, ignoreCase = true) || playlist.isNull("id")) continue
                    val id = playlist.optString("id").takeIf(String::isNotBlank) ?: continue
                    val owner = playlist.owner()
                    add(id to owner)
                }
            }
        }
        val owned = matches.filter { (_, owner) -> config.username.equals(owner, ignoreCase = true) }
        val candidates = owned.ifEmpty { matches.filter { (_, owner) -> owner.isNullOrBlank() } }
            .map { (id, _) -> id }.distinct()
        return when (candidates.size) {
            0 -> throw HomeMusicException(KIDS_PLAYLIST_MISSING)
            1 -> candidates.single()
            else -> throw HomeMusicException(KIDS_PLAYLIST_AMBIGUOUS)
        }
    }

    internal fun kidsPlaylist(id: String): List<Track> {
        val playlist = request("getPlaylist", mapOf("id" to id)).optJSONObject("playlist")
            ?: throw HomeMusicException("Home Music server rejected the request.")
        val owner = playlist.owner()
        if (!playlist.optString("name").equals(KIDS_PLAYLIST_NAME, ignoreCase = true) ||
            !playlist.isNull("id") && playlist.optString("id") != id ||
            owner != null && !config.username.equals(owner, ignoreCase = true)
        ) throw HomeMusicException("The Kids playlist changed. Try again.")
        return playlist.songs("entry")
    }

    internal fun kidsVideoAccess(): KidsVideoAccess {
        val origin = kidsVideoOrigin(config.server) ?: return KidsVideoAccess.EMPTY
        val proof = kidsVideoProof(config, randomSalt())
        val headers = mapOf("X-OpenGroove-Auth" to proof)
        val response = readHomeJson("$origin/og-api/kids/videos", headers, maxChars = 256_000)
        return KidsVideoAccess.fromJson(origin, JSONObject(response))
    }

    internal fun kidsVideoTracks(tracks: List<Track>, access: KidsVideoAccess): Set<String> =
        tracks.filter { resolveId(it.streamUrl, "home-music") in access.ids }.mapTo(mutableSetOf(), Track::id)

    internal fun kidsVideoSource(track: Track): KidsVideoSource =
        kidsVideoAccess().source(resolveId(track.streamUrl, "home-music"))

    private fun JSONObject.owner(): String? = if (isNull("owner")) null
        else optString("owner").takeUnless(String::isBlank)

    private fun resolveId(reference: String, scheme: String): String {
        val uri = URI(reference)
        require(uri.scheme == scheme && config.ownsReference(uri.host) && uri.rawUserInfo == null &&
            uri.port == -1 && uri.rawQuery == null && uri.fragment == null)
        val segment = uri.rawPath.removePrefix("/")
        require(segment.isNotBlank() && !segment.contains('/'))
        return URLDecoder.decode(segment, "UTF-8")
    }

    private fun JSONObject.coverReference(): String = optString("coverArt").takeIf { it.isNotBlank() && it != "null" }
        ?.let { "home-cover://${config.accountKey}/${encodeHome(it)}" }.orEmpty()

    internal fun coverUrl(reference: String) = url("getCoverArt", mapOf(
        "id" to resolveId(reference, "home-cover"), "size" to "512",
    ))

    fun streamUrl(reference: String): String {
        val id = resolveId(reference, "home-music")
        return url("stream", mapOf("id" to id, "format" to "mp3", "maxBitRate" to "192"))
    }

    private fun request(endpoint: String, parameters: Map<String, String> = emptyMap()): JSONObject {
        try {
            val root = JSONObject(transport(url(endpoint, parameters))).getJSONObject("subsonic-response")
            if (root.optString("status") != "ok") {
                throw HomeMusicException(if (root.optJSONObject("error")?.optInt("code") in listOf(40, 41, 50))
                    "Home Music sign-in failed. Check the account and password."
                else "Home Music server rejected the request.")
            }
            return root
        } catch (error: HomeMusicException) { throw error }
        catch (_: Exception) { throw HomeMusicException(HOME_UNAVAILABLE) }
    }

    private fun JSONObject.albums(key: String): List<HomeAlbum> = optJSONArray(key)?.let { array ->
        (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let { album ->
            album.optString("id").takeIf(String::isNotBlank)?.let { HomeAlbum(
                it, album.optString("name"), album.optString("artist"), album.optInt("songCount"),
                album.coverReference(), album.optInt("year"),
            ) }
        } }
    }.orEmpty()

    private fun JSONObject.songs(key: String): List<Track> = optJSONArray(key)?.let { array ->
        (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let { song ->
            val id = song.optString("id")
            if (song.isNull("id") || id.isBlank() || song.optBoolean("isDir") || song.optBoolean("isVideo") ||
                song.optString("type").equals("video", ignoreCase = true) ||
                song.optString("contentType").startsWith("video/", ignoreCase = true)
            ) null else Track(
                id = "home:${config.accountKey}:$id", title = song.optString("title").ifBlank { id },
                artist = song.optString("artist"), album = song.optString("album"),
                durationSeconds = song.optInt("duration"), artworkUrl = song.coverReference(), providerName = "Home Music",
                streamUrl = "home-music://${config.accountKey}/${encodeHome(id)}", sourceUrl = "",
                licenseUrl = "", playbackMode = PlaybackMode.HOME_LIBRARY,
            )
        } }
    }.orEmpty()

    companion object { const val PAGE_SIZE = 50 }
}

private fun randomSalt(): String = ByteArray(16).apply { SecureRandom().nextBytes(this) }
    .joinToString("") { "%02x".format(it) }

private fun readHomeJson(url: String): String = readHomeJson(url, emptyMap(), 4_000_000)

private fun readHomeJson(url: String, headers: Map<String, String>, maxChars: Int): String {
    val connection = URI(url).toURL().openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 15_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/json")
        headers.forEach(connection::setRequestProperty)
        when (connection.responseCode) {
            200 -> Unit
            401, 403 -> throw HomeMusicException("Home Music sign-in failed. Check the account and password.")
            else -> throw HomeMusicException(HOME_UNAVAILABLE)
        }
        return connection.inputStream.bufferedReader().use { reader ->
            // Bound untrusted metadata; never load audio through this path.
            val buffer = CharArray(8192)
            val result = StringBuilder()
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                if (result.length + count > maxChars) throw IOException("Metadata too large")
                result.append(buffer, 0, count)
            }
            result.toString()
        }
    } finally { connection.disconnect() }
}
