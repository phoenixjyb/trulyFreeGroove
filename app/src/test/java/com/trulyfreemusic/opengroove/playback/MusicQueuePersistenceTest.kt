package com.trulyfreemusic.opengroove.playback

import com.trulyfreemusic.opengroove.model.PlaybackMode
import com.trulyfreemusic.opengroove.model.Track
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicQueuePersistenceTest {
    @Test fun privateQueueOmitsServerAddressAndRetainsOpaqueCover() {
        val home = track("private", PlaybackMode.HOME_LIBRARY).copy(
            streamUrl = "home-music://0123456789abcdef0123456789abcdef/song",
            artworkUrl = "home-cover://0123456789abcdef0123456789abcdef/cover%2Fid",
            sourceUrl = "http://192.168.1.2:4533",
            licenseUrl = "",
        )
        val public = track("public")
        val snapshot = MusicQueueSnapshot(listOf(home, public), 0, 8000, true, 2)
        val encoded = encodeMusicQueueSnapshot(snapshot)!!
        val fields = JSONObject(encoded).getJSONArray("tracks")
        assertFalse(fields.getJSONObject(0).has("sourceUrl"))
        assertEquals(public.sourceUrl, fields.getJSONObject(1).getString("sourceUrl"))
        assertFalse(encoded.contains(home.sourceUrl))
        assertEquals(snapshot.copy(tracks = listOf(home.copy(sourceUrl = ""), public)), decodeMusicQueueSnapshot(encoded))
    }

    @Test fun rewritingLegacySnapshotRemovesOnlyPrivateServerAndExternalCover() {
        val public = track("public")
        val home = track("private", PlaybackMode.HOME_LIBRARY).copy(
            streamUrl = "home-music://0123456789abcdef0123456789abcdef/song",
            licenseUrl = "",
        )
        val payload = JSONObject(encodeMusicQueueSnapshot(MusicQueueSnapshot(listOf(public, home), 1, 10_000, true, 2))!!)
        payload.getJSONArray("tracks").getJSONObject(1)
            .put("sourceUrl", "https://music.example.org:9443")
            .put("artworkUrl", "https://music.example.org:9443/art")
        val restored = decodeMusicQueueSnapshot(payload.toString())!!
        val privateTrack = restored.tracks[1]
        assertEquals(public, restored.tracks[0])
        assertEquals("", privateTrack.sourceUrl)
        assertEquals("", privateTrack.artworkUrl)
        assertEquals(home.streamUrl, privateTrack.streamUrl)
        assertEquals(1, restored.currentIndex)
        assertEquals(10_000L, restored.positionMs)
        val rewritten = encodeMusicQueueSnapshot(restored)!!
        assertFalse(rewritten.contains("music.example.org"))
    }

    @Test fun longQueueResumesTheActiveTrackAndKeepsUpcomingTracks() {
        val tracks = (0..800).map { track("song$it") }
        val restored = decodeMusicQueueSnapshot(
            encodeMusicQueueSnapshot(MusicQueueSnapshot(tracks, 585, 29_000, true, 2))!!,
        )!!
        assertEquals(500, restored.tracks.size)
        assertEquals(tracks[585], restored.tracks[restored.currentIndex])
        assertEquals(tracks[586], restored.tracks[restored.currentIndex + 1])
        assertEquals(29_000L, restored.positionMs)
    }

    @Test fun droppingUnplayableActiveTrackDoesNotApplyItsPositionToTheReplacement() {
        val tracks = listOf(track("one"), track("blocked", PlaybackMode.EXTERNAL_ONLY), track("three"))
        val restored = decodeMusicQueueSnapshot(
            encodeMusicQueueSnapshot(MusicQueueSnapshot(tracks, 1, 93_000, false, 0))!!,
        )!!
        assertEquals(tracks[2], restored.tracks[restored.currentIndex])
        assertEquals(0L, restored.positionMs)

        val encoded = JSONObject(encodeMusicQueueSnapshot(MusicQueueSnapshot(listOf(tracks[0], tracks[2]), 0, 75_000, false, 0))!!)
        encoded.getJSONArray("tracks").getJSONObject(0).put("playbackMode", PlaybackMode.EXTERNAL_ONLY.name)
        val decoded = decodeMusicQueueSnapshot(encoded.toString())!!
        assertEquals(listOf(tracks[2]), decoded.tracks)
        assertEquals(0L, decoded.positionMs)
    }

    @Test fun roundTripRetainsQueuePositionAndPlaybackModes() {
        val snapshot = MusicQueueSnapshot(
            tracks = listOf(track("one"), track("two")),
            currentIndex = 1,
            positionMs = 42_500L,
            shuffleEnabled = true,
            repeatMode = 2,
        )

        val restored = decodeMusicQueueSnapshot(encodeMusicQueueSnapshot(snapshot)!!)

        assertEquals(listOf("one", "two"), restored?.tracks?.map(Track::id))
        assertEquals(1, restored?.currentIndex)
        assertEquals(42_500L, restored?.positionMs)
        assertTrue(restored?.shuffleEnabled == true)
        assertEquals(2, restored?.repeatMode)
    }

    @Test fun restoreFailsClosedAndRemapsTheCurrentTrack() {
        val snapshot = MusicQueueSnapshot(
            tracks = listOf(
                track("external", playbackMode = PlaybackMode.EXTERNAL_ONLY),
                track("allowed"),
            ),
            currentIndex = 1,
            positionMs = 1_000L,
            shuffleEnabled = false,
            repeatMode = 0,
        )

        val restored = decodeMusicQueueSnapshot(encodeMusicQueueSnapshot(snapshot)!!)

        assertEquals(listOf("allowed"), restored?.tracks?.map(Track::id))
        assertEquals(0, restored?.currentIndex)
        assertFalse(restored?.shuffleEnabled ?: true)
    }

    @Test fun duplicateTracksRetainTheExactCurrentQueuePosition() {
        val duplicate = track("same")
        val snapshot = MusicQueueSnapshot(
            tracks = listOf(duplicate, duplicate),
            currentIndex = 1,
            positionMs = 8_000L,
            shuffleEnabled = false,
            repeatMode = 0,
        )

        val restored = decodeMusicQueueSnapshot(encodeMusicQueueSnapshot(snapshot)!!)

        assertEquals(2, restored?.tracks?.size)
        assertEquals(1, restored?.currentIndex)
    }

    @Test fun malformedOrUnlicensedQueuesAreNotRestored() {
        assertNull(decodeMusicQueueSnapshot("not-json"))
        assertNull(
            encodeMusicQueueSnapshot(
                MusicQueueSnapshot(
                    tracks = listOf(track("external", playbackMode = PlaybackMode.EXTERNAL_ONLY)),
                    currentIndex = 0,
                    positionMs = 0L,
                    shuffleEnabled = false,
                    repeatMode = 0,
                ),
            ),
        )
    }

    private fun track(id: String, playbackMode: PlaybackMode = PlaybackMode.DIRECT_AUTHORIZED) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        durationSeconds = 120,
        artworkUrl = "https://example.com/$id.jpg",
        providerName = "Test Commons",
        streamUrl = "https://example.com/$id.ogg",
        sourceUrl = "https://example.com/source/$id",
        licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
        playbackMode = playbackMode,
    )
}
