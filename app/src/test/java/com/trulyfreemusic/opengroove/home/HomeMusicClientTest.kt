package com.trulyfreemusic.opengroove.home

import com.trulyfreemusic.opengroove.model.PlaybackMode
import java.net.ServerSocket
import kotlin.concurrent.thread
import java.net.URI
import java.net.URLDecoder
import org.junit.Assert.*
import org.junit.Test

class HomeMusicClientTest {
    private val config = HomeMusicConfig("http://192.168.1.20:4533/", "listener", "sesame")

    @Test fun renamedServerRestoresSavedLoginAndQueuedTracksForTheSameAccount() {
        val old = HomeMusicConfig("https://old.example.org:9443", "listener", "pw")
        val servers = HomeMusicServers("https://music.example.org:9443", old.server)
        val restored = HomeMusicConfig.fromSaved(old.server, old.username, old.password, servers)
        assertEquals("https://music.example.org:9443", restored.server)
        val reference = "home-music://${old.accountKey}/track"
        val client = HomeMusicClient(restored)
        assertTrue(client.url("ping").startsWith("${restored.server}/rest/ping.view?"))
        assertTrue(client.streamUrl(reference).startsWith("${restored.server}/rest/stream.view?"))
        val otherUser = HomeMusicConfig(restored.server, "another", "pw", servers)
        assertThrows(IllegalArgumentException::class.java) { HomeMusicClient(otherUser).streamUrl(reference) }
        assertThrows(IllegalArgumentException::class.java) { HomeMusicClient(config).streamUrl(reference) }
        for (custom in listOf(config.server, old.server + "/other", "https://old.example.org")) {
            assertEquals(custom, HomeMusicConfig.fromSaved(custom, old.username, old.password, servers).server)
        }
    }

    @Test fun unconfiguredMigrationLeavesSavedAccountsAlone() {
        assertEquals(homeMusicServers.current, HomeMusicState().server)
        val old = "https://old.example.org:9443"
        for (servers in listOf(HomeMusicServers("", old), HomeMusicServers("https://new.example.org", ""))) {
            assertEquals(old, HomeMusicConfig.fromSaved(old, "listener", "pw", servers).server)
        }
    }

    @Test fun tokenAuthMatchesProtocolAndDoesNotSendPassword() {
        val params = params(HomeMusicClient(config).url("ping", salt = "c19b2d"))
        assertEquals("26719a1196d2a940705a59634eb18eab", params["t"])
        assertEquals("1.16.1", params["v"])
        assertEquals("OpenGroove", params["c"])
        assertFalse(params.containsKey("p"))
        assertFalse(config.toString().contains("sesame"))
        assertNotEquals(HomeMusicClient(config).url("ping"), HomeMusicClient(config).url("ping"))
    }
    @Test fun serverAllowsPrivateLanHttpOrHttpsDnsAndCanonicalizesIdentity() {
        listOf("http://example.com", "http://8.8.8.8", "https://8.8.8.8", "http://8.8.8.8", "http://music.example.org", "https://bad..example.org", "https://-bad.example.org", "file:///tmp/a", "http://user:pass@192.168.1.1", "http://192.168.1.1/?p=secret", "http://192.168.1.1/#x", "http://192.168.001.1", "http://192.168.1.1/../a", "https://music.example.org/%2e%2e/private").forEach { url ->
            assertTrue(url, runCatching { HomeMusicConfig(url, "a", "b") }.isFailure)
        }
        assertEquals("http://192.168.1.20:4533", config.server)
        assertEquals("https://10.0.0.4/music", HomeMusicConfig("https://10.0.0.4/music/", "a", "b").server)
        assertEquals("https://music.example.org/navidrome", HomeMusicConfig("HTTPS://Music.Example.Org/navidrome/", "a", "b").server)
    }
    @Test fun albumAndSearchUsePagingAndSongsAreCredentialFreeReferences() {
        val urls = mutableListOf<String>()
        val client = HomeMusicClient(config) { url ->
            urls += url
            when {
                "getAlbumList2" in url -> response("\"albumList2\":{\"album\":[{\"id\":\"a\",\"name\":\"家 Music\",\"artist\":\"Artist\",\"songCount\":2}]}")
                "getAlbum.view" in url -> response("\"album\":{\"song\":[{\"id\":\"x\",\"title\":\"Tone\",\"duration\":12},{\"id\":\"video\",\"isVideo\":true}]}")
                else -> response("\"searchResult3\":{\"song\":[{\"id\":\"x\",\"title\":\"Tone\"}]}")
            }
        }
        assertEquals("家 Music", client.albums(50).single().title)
        assertEquals("50", params(urls.last())["offset"])
        val song = client.album("a").single()
        assertEquals(PlaybackMode.HOME_LIBRARY, song.playbackMode)
        assertTrue(song.isDirectPlaybackAllowed())
        assertTrue(song.streamUrl.startsWith("home-music://"))
        assertEquals("", song.artworkUrl)
        assertFalse(song.toString().contains("sesame"))
        assertEquals("", song.licenseUrl)
        assertEquals("Tone", client.search("家 & Music", 50, 100).songs.single().title)
        assertEquals("家 & Music", params(urls.last())["query"])
        assertEquals("100", params(urls.last())["songOffset"])
        val stream = params(client.streamUrl(song.streamUrl))
        assertEquals("mp3", stream["format"])
        assertEquals("192", stream["maxBitRate"])
        assertEquals("x", stream["id"])
        assertEquals("folder/家 + song", params(client.streamUrl("home-music://${config.accountKey}/${encodeHome("folder/家 + song")}"))["id"])
        assertTrue(runCatching { HomeMusicClient(HomeMusicConfig(config.server, "other", "pw")).streamUrl(song.streamUrl) }.isFailure)
    }
    @Test fun serverAndAuthenticationNeverEnterHomeMusicTrackMetadata() {
        val client = HomeMusicClient(config) {
            response(""" "album":{"coverArt":"art/a + 音","song":[{"id":"song1","title":"Song"}]} """)
        }
        val song = client.album("a").single()
        assertEquals("", song.sourceUrl)
        assertFalse(song.toString().contains(config.server))
        assertFalse(song.toString().contains(config.username))
        assertFalse(song.toString().contains(config.password))
        assertTrue(song.artworkUrl.startsWith("home-cover://${config.accountKey}/"))
        assertFalse(song.artworkUrl.contains('?'))
        val art = client.coverUrl(song.artworkUrl)
        assertEquals("art/a + 音", params(art)["id"])
        assertEquals("512", params(art)["size"])
        assertNotEquals(art, client.coverUrl(song.artworkUrl))
        val other = HomeMusicClient(HomeMusicConfig(config.server, "other", "pw"))
        for (bad in listOf(song.streamUrl, song.artworkUrl + "?t=secret", "https://example.org/cover")) {
            assertThrows(IllegalArgumentException::class.java) { client.coverUrl(bad) }
        }
        assertThrows(IllegalArgumentException::class.java) { other.coverUrl(song.artworkUrl) }
    }

    @Test fun metadataMapsLargeAndMissingCoversSafely() {
        val client = HomeMusicClient(config) {
            response(""" "albumList2":{"album":[{"id":"a","coverArt":"abc","year":2020},{"id":"b","coverArt":null}]} """)
        }
        val albums = client.albums()
        assertEquals(2020, albums[0].year)
        assertEquals("abc", params(client.coverUrl(albums[0].artwork))["id"])
        assertTrue(albums[1].artwork.isBlank())
        val image = byteArrayOf(1, 2, 3)
        assertArrayEquals(image, readCoverBytes(image.inputStream()))
        assertNull(readCoverBytes(ByteArray(2 * 1024 * 1024 + 1).inputStream()))
    }

    @Test fun savedAccountOnlyBrowsesOnFirstVisitAndExplainsEmptyPages() {
        val saved = HomeMusicState(configured = true)
        assertTrue(saved.needsInitialBrowse)
        assertFalse(HomeMusicState().needsInitialBrowse)
        assertNull(saved.emptyMessage)
        val page = saved.copy(visited = true)
        assertFalse(page.needsInitialBrowse)
        assertTrue(page.emptyMessage!!.contains("scan"))
        assertNull(page.copy(loading = true).emptyMessage)
        assertNull(page.copy(error = HOME_UNAVAILABLE).emptyMessage)
        assertTrue(page.copy(searching = true).emptyMessage!!.contains("No matches"))
        val album = HomeAlbum("a","A","Artist",0)
        val detail = page.copy(albums = listOf(album), selectedAlbum = album, searching = true)
        assertEquals("No playable tracks in this album.", detail.emptyMessage)
    }

    @Test fun networkFailureIsRedactedAndIndependentOfWiFi() {
        val client = HomeMusicClient(config) { throw java.io.IOException(config.server) }
        val failure = assertThrows(HomeMusicException::class.java) { client.ping() }
        assertEquals(HOME_UNAVAILABLE, failure.uiMessage)
        assertFalse(failure.uiMessage.contains("Wi-Fi"))
    }

    @Test fun serverErrorsAreRedactedAndEmptyLibrariesWork() {
        val empty = HomeMusicClient(config) { response("\"searchResult3\":{}") }
        assertTrue(empty.search("x").songs.isEmpty())
        val rejected = HomeMusicClient(config) { """{"subsonic-response":{"status":"failed","error":{"code":40,"message":"sesame"}}}""" }
        val error = runCatching { rejected.ping() }.exceptionOrNull()!!
        assertTrue(error.message!!.contains("sign-in failed"))
        assertFalse(error.toString().contains("sesame"))
    }
    @Test fun realHttpPathRejectsRedirectsAndParsesJson() {
        val server = ServerSocket(0, 2, java.net.InetAddress.getByName("127.0.0.1"))
        val worker = thread {
            repeat(2) { index ->
                server.accept().use { socket ->
                    socket.soTimeout = 5_000
                    val reader = socket.getInputStream().bufferedReader()
                    while (!reader.readLine().isNullOrEmpty()) { /* consume headers */ }
                    val response = if (index == 0) {
                        val body = response("\"version\":\"1.16.1\"")
                        "HTTP/1.1 200 OK\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n$body"
                    } else "HTTP/1.1 302 Found\r\nLocation: http://8.8.8.8/should-never-be-followed\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().write(response.toByteArray())
                }
            }
        }
        try {
            val api = HomeMusicClient(HomeMusicConfig("http://127.0.0.1:${server.localPort}", "a", "b"))
            api.ping()
            assertTrue(runCatching { api.ping() }.exceptionOrNull() is HomeMusicException)
        } finally { server.close(); worker.join(5_000) }
    }

    private fun response(body: String) = "{\"subsonic-response\":{\"status\":\"ok\",$body}}"
    private fun params(url: String) = URI(url).rawQuery.split('&').associate {
        val pair = it.split('=', limit = 2)
        URLDecoder.decode(pair[0], "UTF-8") to URLDecoder.decode(pair[1], "UTF-8")
    }
}
