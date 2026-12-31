package com.trulyfreemusic.opengroove.library

import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRefreshTest {
    @Test
    fun podcastBackgroundRefreshDiscardsResponseAfterUnsubscribe() = runBlocking {
        val dao = RecordingLibraryDao(show = podcastShow(subscribed = true))
        val response = podcastShow(subscribed = true).copy(title = "Updated title")
        dao.show = dao.show?.copy(subscribed = false, subscribedAt = 20L)

        dao.savePodcastFeed(response, emptyList(), requireSubscription = true)

        assertEquals(podcastShow(subscribed = false).copy(subscribedAt = 20L), dao.show)
        assertEquals(0, dao.podcastMetadataWrites)
    }

    @Test
    fun foregroundPodcastRefreshKeepsLatestSubscriptionState() = runBlocking {
        val dao = RecordingLibraryDao(show = podcastShow(subscribed = false).copy(subscribedAt = 20L))
        val response = podcastShow(subscribed = true).copy(title = "Updated title")

        dao.savePodcastFeed(response, emptyList(), requireSubscription = false)

        assertEquals(response.copy(subscribed = false, subscribedAt = 20L), dao.show)
        assertEquals(1, dao.podcastMetadataWrites)
    }

    @Test
    fun expiredVideoKeepsCanonicalBookmarkWithoutApiMetadata() {
        val video = videoEntity().toYouTubeVideo(now = videoEntity().metadataRefreshedAtMs + YOUTUBE_METADATA_MAX_AGE_MS)
        assertEquals("https://www.youtube.com/watch?v=M7lc1UVf-VE", video.watchUrl())
        assertTrue(video.title.isEmpty())
        assertTrue(video.channelTitle.isEmpty())
        assertTrue(video.thumbnailUrl.isEmpty())
        assertEquals(0, video.durationSeconds)
        assertEquals(0L, video.publishedAtMs)
        assertFalse(video.embeddable)
        assertNull(video.madeForKids)
        assertFalse(video.isLive)
        assertEquals(0L, video.metadataRefreshedAtMs)
        assertFalse(video.isWatchable())
    }

    @Test
    fun refreshDoesNotRecreateADeletedBookmark() = runBlocking {
        val dao = RecordingLibraryDao()
        dao.applySavedYouTubeVideoRefresh(videoEntity())
        assertNull(dao.video)
    }

    @Test
    fun refreshedBookmarkKeepsSavedTimestampAndCanBeRemovedAfterExpiry() = runBlocking {
        val dao = RecordingLibraryDao(video = videoEntity().copy(metadataRefreshedAtMs = 0L))
        dao.applySavedYouTubeVideoRefresh(videoEntity().copy(savedAt = 0L))
        assertEquals(videoEntity(), dao.video)

        dao.toggleSavedYouTubeVideo(videoEntity().copy(metadataRefreshedAtMs = 0L))
        assertNull(dao.video)
    }

    @Test
    fun newPlaylistRetainsSelectedTrackAndRejectsDuplicateName() = runBlocking {
        val dao = RecordingLibraryDao()
        val list = PlaylistEntity("Evening", 1L)
        val first = PlaylistTrackEntity(
            "Evening", "id", 0, "Song", "Artist", "Album", 100, "", "Home Music",
            "home-music://account/song", "", "", "HOME_LIBRARY",
        )

        assertTrue(dao.createPlaylistWithTrack(list, first))
        assertFalse(dao.createPlaylistWithTrack(list, first.copy(trackId = "second")))
        assertEquals(first, dao.savedTrack)
    }

    private class RecordingLibraryDao(
        var show: PodcastShowEntity? = null,
        var video: SavedYouTubeVideoEntity? = null,
    ) : LibraryDao by unusedDao {
        private var savedPlaylist: PlaylistEntity? = null
        var savedTrack: PlaylistTrackEntity? = null
            private set

        override suspend fun createPlaylistWithTrack(playlist: PlaylistEntity, first: PlaylistTrackEntity?) =
            super<LibraryDao>.createPlaylistWithTrack(playlist, first)

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
            if (savedPlaylist != null) return -1L
            savedPlaylist = playlist
            return 1L
        }

        override suspend fun insertPlaylistTrack(track: PlaylistTrackEntity) {
            savedTrack = track
        }

        var podcastMetadataWrites = 0
            private set

        override suspend fun podcastShow(feedUrl: String): PodcastShowEntity? = show

        override suspend fun upsertPodcastShow(show: PodcastShowEntity) {
            this.show = show
        }

        override suspend fun replacePodcastMetadata(feedUrl: String, episodes: List<PodcastEpisodeEntity>) {
            podcastMetadataWrites += 1
        }

        override suspend fun savePodcastFeed(
            show: PodcastShowEntity,
            episodes: List<PodcastEpisodeEntity>,
            requireSubscription: Boolean,
        ) = super<LibraryDao>.savePodcastFeed(show, episodes, requireSubscription)

        override suspend fun savedYouTubeVideo(videoId: String): SavedYouTubeVideoEntity? = video

        override suspend fun upsertSavedYouTubeVideo(video: SavedYouTubeVideoEntity) {
            this.video = video
        }

        override suspend fun deleteSavedYouTubeVideo(videoId: String) {
            video = null
        }

        override suspend fun updateSavedYouTubeVideo(video: SavedYouTubeVideoEntity) {
            checkNotNull(this.video)
            this.video = video
        }

        override suspend fun applySavedYouTubeVideoRefresh(video: SavedYouTubeVideoEntity) =
            super<LibraryDao>.applySavedYouTubeVideoRefresh(video)

        override suspend fun toggleSavedYouTubeVideo(video: SavedYouTubeVideoEntity) =
            super<LibraryDao>.toggleSavedYouTubeVideo(video)
    }

    private companion object {
        val unusedDao: LibraryDao = Proxy.newProxyInstance(
            LibraryDao::class.java.classLoader,
            arrayOf(LibraryDao::class.java),
        ) { _, method, _ -> error("Unexpected DAO call: ${method.name}") } as LibraryDao

        fun podcastShow(subscribed: Boolean) = PodcastShowEntity(
            feedUrl = "https://publisher.example.org/rss",
            catalogId = "one",
            title = "Test podcast",
            author = "",
            description = "",
            artworkUrl = "",
            websiteUrl = "",
            genre = "",
            country = "",
            subscribed = subscribed,
            subscribedAt = 10L,
            lastRefreshedAt = 15L,
        )

        fun videoEntity() = SavedYouTubeVideoEntity(
            videoId = "M7lc1UVf-VE",
            title = "Video title",
            channelTitle = "Channel title",
            thumbnailUrl = "https://i.ytimg.com/example",
            durationSeconds = 100,
            publishedAtMs = 1000L,
            embeddable = true,
            madeForKids = false,
            isLive = true,
            metadataRefreshedAtMs = 10_000L,
            savedAt = 11_000L,
        )
    }
}
