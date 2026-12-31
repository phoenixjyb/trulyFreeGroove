package com.trulyfreemusic.opengroove.playback

import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMusicDataSourceTest {
    @Test fun ignoredRangeResponseCanBeSkippedLocallyToRequestedPosition() {
        val source = ByteArrayInputStream("0123456789".toByteArray())
        skipHomeMusicBytes(source, 4)
        assertEquals('4'.code, source.read())
    }

    @Test fun homeMusicStreamingConnectionDoesNotFollowAuthenticatedRedirects() {
        val server = ServerSocket(0, 2, java.net.InetAddress.getByName("127.0.0.1"))
        server.soTimeout = 1_500
        val requests = AtomicInteger()
        val worker = thread {
            try {
                while (true) {
                    server.accept().use { socket ->
                        requests.incrementAndGet()
                        socket.soTimeout = 2_000
                        val reader = socket.getInputStream().bufferedReader()
                        while (!reader.readLine().isNullOrEmpty()) { /* consume headers */ }
                        val response = "HTTP/1.1 302 Found\r\nLocation: http://127.0.0.1:${server.localPort}/other-host\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        socket.getOutputStream().write(response.toByteArray())
                    }
                }
            } catch (_: SocketTimeoutException) {
                // No second request means the redirect was not followed.
            } catch (_: java.net.SocketException) {
                // Test teardown closes the listening socket.
            }
        }
        try {
            val connection = openHomeMusicConnection("http://127.0.0.1:${server.localPort}/stream?token=secret")
            try {
                assertEquals(302, connection.responseCode)
                assertEquals(false, connection.instanceFollowRedirects)
            } finally {
                connection.disconnect()
            }
        } finally {
            server.close()
            worker.join(2_000)
        }
        assertEquals("redirect must not issue a request to its Location", 1, requests.get())
    }
}
