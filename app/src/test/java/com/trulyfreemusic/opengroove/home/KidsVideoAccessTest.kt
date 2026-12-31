package com.trulyfreemusic.opengroove.home

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import kotlin.concurrent.thread

class KidsVideoAccessTest {
    private val origin = "https://music.example.org:9443"
    private val token = "a".repeat(64)

    @Test fun videoOriginsUseHttpsOrExactLocalFixture() {
        assertEquals(origin, kidsVideoOrigin("$origin/navidrome"))
        assertEquals("http://127.0.0.1:19641", kidsVideoOrigin("http://127.0.0.1:19641/navidrome"))
        assertNull(kidsVideoOrigin("http://192.168.0.10:4533"))
    }

    @Test fun sourceAuthorizesOnlyListedIdsAndKeepsTokensOutOfUrls() {
        val access = KidsVideoAccess.fromJson(origin, JSONObject(
            """{"ids":["track/+１","default"],"token":"$token","noLyricsIds":["track/+１","other"]}""",
        ))
        val source = access.source("track/+１")
        assertTrue(source.hasNoLyricsVersion)
        assertEquals("$origin/og-api/video?id=track%2F%2B%EF%BC%91", source.url(lyrics = true))
        assertEquals(source.url(lyrics = true) + "&lyrics=off", source.url(lyrics = false))
        assertEquals(token, source.requestHeaders["X-OpenGroove-Video"])
        assertFalse(source.toString().contains(token))
        assertFalse(access.toString().contains(token))
        val default = access.source("default")
        assertFalse(default.hasNoLyricsVersion)
        assertEquals(default.url(lyrics = true), default.url(lyrics = false))
        assertThrows(HomeMusicException::class.java) { access.source("other") }
        assertThrows(HomeMusicException::class.java) {
            KidsVideoAccess.fromJson(origin, JSONObject("""{"ids":["default"],"token":"broken"}"""))
        }
    }

    @Test fun videoDiscoveryUsesSameOriginAndHeaderOnlyAuth() {
        val local = InetAddress.getByName("127.0.0.1")
        ServerSocket(0, 1, local).use { server ->
            var requestLine = ""
            var proof = ""
            val worker = thread {
                server.accept().use { socket ->
                    socket.soTimeout = 5_000
                    val reader = socket.getInputStream().bufferedReader()
                    requestLine = reader.readLine()
                    while (true) {
                        val line = reader.readLine()
                        if (line.isNullOrEmpty()) break
                        if (line.substringBefore(':').equals("X-OpenGroove-Auth", ignoreCase = true)) {
                            proof = line.substringAfter(':').trim()
                        }
                    }
                    val payload = """{"ids":["example"],"token":"$token"}"""
                    socket.getOutputStream().write(
                        ("HTTP/1.1 200 OK\r\nContent-Length: ${payload.length}\r\nConnection: close\r\n\r\n" + payload)
                            .toByteArray(),
                    )
                }
            }
            val config = HomeMusicConfig("http://127.0.0.1:${server.localPort}/navidrome", "Listener & friends", "test-secret")
            try {
                val access = HomeMusicClient(config).kidsVideoAccess()
                assertEquals(setOf("example"), access.ids)
                worker.join(5_000)
                assertEquals("GET /og-api/kids/videos HTTP/1.1", requestLine)
                val params = proof.split('&').associate {
                    it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
                }
                val salt = params.getValue("s")
                assertTrue(Regex("[0-9a-f]{32}").matches(salt))
                assertEquals(config.username, params["u"])
                assertEquals(digest("MD5", config.password + salt), params["t"])
                assertFalse(proof.contains(config.password))
            } finally {
                server.close()
                worker.join(5_000)
            }
        }
    }
}
