package com.trulyfreemusic.opengroove.library

import android.content.Context
import com.trulyfreemusic.opengroove.model.PlaybackMode
import com.trulyfreemusic.opengroove.model.Track
import com.trulyfreemusic.opengroove.podcast.PodcastEpisode
import com.trulyfreemusic.opengroove.podcast.PodcastProgressPolicy
import com.trulyfreemusic.opengroove.podcast.PodcastShow
import com.trulyfreemusic.opengroove.radio.RadioStation
import com.trulyfreemusic.opengroove.radio.toRadioStationOrNull
import com.trulyfreemusic.opengroove.youtube.YouTubePlaybackPolicy
import com.trulyfreemusic.opengroove.youtube.YouTubeVideo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import org.json.JSONArray
import org.json.JSONObject

class LibraryRepository(private val context: Context) {
    private val dao = OpenGrooveDatabase.get(context).libraryDao()

    val playlists: Flow<Map<String, List<Track>>> = combine(
        dao.observePlaylists(),
        dao.observePlaylistTracks(),
    ) { playlists, tracks ->
        val byPlaylist = tracks.groupBy(PlaylistTrackEntity::playlistName)
        playlists.associate { playlist ->
            playlist.name to byPlaylist[playlist.name].orEmpty().map(PlaylistTrackEntity::toTrack)
        }
    }

    val savedStations: Flow<List<RadioStation>> =
        dao.observeSavedStations().map { stations -> stations.map(SavedStationEntity::toRadioStation) }

    val recentStations: Flow<List<RadioStation>> =
        dao.observeRecentStations().map { stations -> stations.map(RecentStationEntity::toRadioStation) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val savedYouTubeVideos: Flow<List<YouTubeVideo>> =
        dao.observeSavedYouTubeVideos().transformLatest { videos ->
            val now = System.currentTimeMillis()
            emit(videos.map { it.toYouTubeVideo(now) })
            if (videos.any { it.metadataRefreshedAtMs != 0L && !it.hasFreshMetadata(now) }) {
                clearExpiredYouTubeMetadata(now)
            } else {
                val nextExpiry = videos.filter { it.hasFreshMetadata(now) }
                    .minOfOrNull { it.metadataRefreshedAtMs + YOUTUBE_METADATA_MAX_AGE_MS }
                if (nextExpiry != null) {
                    delay((nextExpiry - now).coerceAtLeast(1L))
                    clearExpiredYouTubeMetadata()
                }
            }
        }

    val subscriptions: Flow<List<PodcastShow>> =
        dao.observeSubscriptions().map { shows -> shows.map(PodcastShowEntity::toPodcastShow) }

    val unplayedPodcastEpisodes: Flow<List<PodcastEpisode>> =
        dao.observeUnplayedPodcastEpisodes().map { episodes -> episodes.map(PodcastEpisodeEntity::toPodcastEpisode) }

    suspend fun subscribedPodcasts(): List<PodcastShow> =
        dao.subscribedPodcastShows().map(PodcastShowEntity::toPodcastShow)

    suspend fun migrateLegacyData() {
        dao.clearHomeMusicSourceUrls()
        val migrationPreferences = context.getSharedPreferences("open_groove_room_migration", Context.MODE_PRIVATE)
        if (migrationPreferences.getBoolean(MIGRATION_KEY, false)) return

        val now = System.currentTimeMillis()
        legacyPlaylists().entries.forEachIndexed { playlistIndex, (name, tracks) ->
            dao.insertPlaylist(PlaylistEntity(name, now + playlistIndex))
            tracks.forEachIndexed { position, track ->
                dao.insertPlaylistTrack(track.toEntity(name, position))
            }
        }
        legacyStations("open_groove_radio", "saved_stations_v1").forEachIndexed { index, station ->
            dao.upsertSavedStation(station.toSavedEntity(now - index))
        }
        legacyStations("open_groove_recent_radio", "recent_stations_v1").forEachIndexed { index, station ->
            dao.upsertRecentStation(station.toRecentEntity(now - index))
        }
        dao.trimRecentStations()
        migrationPreferences.edit().putBoolean(MIGRATION_KEY, true).apply()
    }

    suspend fun createPlaylist(name: String, first: Track?): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank() || cleanName.length > 50) return false
        return dao.createPlaylistWithTrack(
            PlaylistEntity(cleanName, System.currentTimeMillis()), first?.toEntity(cleanName, 0),
        )
    }

    suspend fun addToPlaylist(playlistName: String, track: Track) {
        dao.insertPlaylistTrack(track.toEntity(playlistName, dao.nextPlaylistPosition(playlistName)))
    }

    suspend fun removeFromPlaylist(playlistName: String, trackId: String) =
        dao.removePlaylistTrack(playlistName, trackId)

    suspend fun toggleSavedStation(station: RadioStation) {
        if (dao.isStationSaved(station.id)) dao.deleteSavedStation(station.id)
        else dao.upsertSavedStation(station.toSavedEntity(System.currentTimeMillis()))
    }

    suspend fun recordRecentStation(station: RadioStation) {
        dao.upsertRecentStation(station.toRecentEntity(System.currentTimeMillis()))
        dao.trimRecentStations()
    }

    suspend fun clearRecentStations() = dao.clearRecentStations()

    suspend fun toggleSavedYouTubeVideo(video: YouTubeVideo) {
        if (!YouTubePlaybackPolicy.isCanonicalVideoId(video.videoId)) return
        val now = System.currentTimeMillis()
        val saved = video.toEntity(savedAt = now)
        dao.toggleSavedYouTubeVideo(if (saved.hasFreshMetadata(now)) saved else saved.withoutMetadata())
    }

    suspend fun clearExpiredYouTubeMetadata(now: Long = System.currentTimeMillis()) =
        dao.clearExpiredYouTubeMetadata(now - YOUTUBE_METADATA_MAX_AGE_MS, now)

    suspend fun savedYouTubeVideoIdsWithoutMetadata(): List<String> =
        dao.savedYouTubeVideoIdsWithoutMetadata()

    suspend fun refreshSavedYouTubeVideos(videos: List<YouTubeVideo>) {
        val now = System.currentTimeMillis()
        videos.forEach { video ->
            val metadata = video.toEntity(savedAt = 0L)
            if (metadata.hasFreshMetadata(now)) dao.applySavedYouTubeVideoRefresh(metadata)
        }
    }

    fun episodes(feedUrl: String): Flow<List<PodcastEpisode>> =
        dao.observePodcastEpisodes(feedUrl).map { episodes -> episodes.map(PodcastEpisodeEntity::toPodcastEpisode) }

    suspend fun cachedEpisodes(feedUrl: String): List<PodcastEpisode> =
        dao.podcastEpisodes(feedUrl).map(PodcastEpisodeEntity::toPodcastEpisode)

    suspend fun upsertPodcast(
        show: PodcastShow,
        episodes: List<PodcastEpisode>,
        requireSubscription: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        dao.savePodcastFeed(
            show = show.toEntity(subscribed = false, subscribedAt = now, refreshedAt = now),
            episodes = episodes.take(MAX_CACHED_EPISODES_PER_FEED).map(PodcastEpisode::toEntity),
            requireSubscription = requireSubscription,
        )
        dao.pruneUnsubscribedPodcastCache(MAX_CACHED_UNSUBSCRIBED_FEEDS)
    }

    suspend fun setPodcastSubscribed(show: PodcastShow, subscribed: Boolean) {
        dao.updatePodcastSubscription(show.toEntity(subscribed, System.currentTimeMillis(), 0L))
        dao.pruneUnsubscribedPodcastCache(MAX_CACHED_UNSUBSCRIBED_FEEDS)
    }

    suspend fun episode(episodeId: String): PodcastEpisode? =
        dao.podcastEpisode(episodeId)?.toPodcastEpisode()

    suspend fun updateEpisodeProgress(episodeId: String, positionMs: Long, durationMs: Long) {
        val safeDuration = durationMs.coerceAtLeast(0L)
        val completed = PodcastProgressPolicy.isCompleted(positionMs, safeDuration)
        dao.updateEpisodeProgress(
            episodeId = episodeId,
            positionMs = if (completed) 0L else positionMs.coerceAtLeast(0L),
            durationMs = safeDuration,
            completed = completed,
        )
    }

    suspend fun setEpisodeCompleted(episodeId: String, completed: Boolean) =
        dao.setEpisodeCompleted(episodeId, completed)

    private fun legacyPlaylists(): Map<String, List<Track>> = runCatching {
        val payload = context.getSharedPreferences("open_groove_playlists", Context.MODE_PRIVATE)
            .getString("playlists_v1", null) ?: return@runCatching emptyMap()
        decodeLegacyPlaylists(payload)
    }.getOrDefault(emptyMap())

    private fun legacyStations(preferenceName: String, key: String): List<RadioStation> = runCatching {
        val payload = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
            .getString(key, null) ?: return@runCatching emptyList()
        decodeLegacyStations(payload)
    }.getOrDefault(emptyList())

    private companion object {
        const val MIGRATION_KEY = "preferences_to_room_v1"
        const val MAX_CACHED_EPISODES_PER_FEED = 250
        const val MAX_CACHED_UNSUBSCRIBED_FEEDS = 10
    }
}

internal fun decodeLegacyPlaylists(payload: String): Map<String, List<Track>> {
    val root = JSONObject(payload)
    return buildMap {
        root.keys().forEach { name ->
            val array = root.optJSONArray(name) ?: JSONArray()
            put(name, buildList {
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.toLegacyTrackOrNull()?.let(::add)
                }
            })
        }
    }
}

internal fun decodeLegacyStations(payload: String): List<RadioStation> {
    val array = JSONArray(payload)
    return buildList {
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.toRadioStationOrNull()?.let(::add)
        }
    }
}

private fun JSONObject.toLegacyTrackOrNull(): Track? = runCatching {
    Track(
        id = getString("id"),
        title = getString("title"),
        artist = getString("artist"),
        album = optString("album"),
        durationSeconds = optInt("durationSeconds"),
        artworkUrl = optString("artworkUrl"),
        providerName = getString("providerName"),
        streamUrl = optString("streamUrl"),
        sourceUrl = optString("sourceUrl"),
        licenseUrl = optString("licenseUrl"),
        playbackMode = runCatching { PlaybackMode.valueOf(optString("playbackMode")) }
            .getOrDefault(PlaybackMode.EXTERNAL_ONLY),
    )
}.getOrNull()

private fun Track.toEntity(playlistName: String, position: Int) = PlaylistTrackEntity(
    playlistName = playlistName,
    trackId = id,
    position = position,
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds,
    artworkUrl = artworkUrl,
    providerName = providerName,
    streamUrl = streamUrl,
    sourceUrl = if (playbackMode == PlaybackMode.HOME_LIBRARY) "" else sourceUrl,
    licenseUrl = licenseUrl,
    playbackMode = playbackMode.name,
)

private fun PlaylistTrackEntity.toTrack() = Track(
    id = trackId,
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds,
    artworkUrl = artworkUrl,
    providerName = providerName,
    streamUrl = streamUrl,
    sourceUrl = if (playbackMode == PlaybackMode.HOME_LIBRARY.name) "" else sourceUrl,
    licenseUrl = licenseUrl,
    playbackMode = runCatching { PlaybackMode.valueOf(playbackMode) }.getOrDefault(PlaybackMode.EXTERNAL_ONLY),
)

private fun YouTubeVideo.toEntity(savedAt: Long) = SavedYouTubeVideoEntity(
    videoId = videoId,
    title = title,
    channelTitle = channelTitle,
    thumbnailUrl = thumbnailUrl,
    durationSeconds = durationSeconds,
    publishedAtMs = publishedAtMs,
    embeddable = embeddable,
    madeForKids = madeForKids,
    isLive = isLive,
    metadataRefreshedAtMs = metadataRefreshedAtMs,
    savedAt = savedAt,
)

internal const val YOUTUBE_METADATA_MAX_AGE_MS = 30L * 24L * 60L * 60L * 1_000L

internal fun SavedYouTubeVideoEntity.hasFreshMetadata(now: Long): Boolean =
    metadataRefreshedAtMs > 0L && metadataRefreshedAtMs <= now &&
        metadataRefreshedAtMs > now - YOUTUBE_METADATA_MAX_AGE_MS

private fun SavedYouTubeVideoEntity.withoutMetadata() = copy(
    title = "",
    channelTitle = "",
    thumbnailUrl = "",
    durationSeconds = 0,
    publishedAtMs = 0L,
    embeddable = false,
    madeForKids = null,
    isLive = false,
    metadataRefreshedAtMs = 0L,
)

internal fun SavedYouTubeVideoEntity.toYouTubeVideo(now: Long): YouTubeVideo {
    val metadata = if (hasFreshMetadata(now)) this else withoutMetadata()
    return YouTubeVideo(
        videoId = videoId,
        title = metadata.title,
        channelTitle = metadata.channelTitle,
        thumbnailUrl = metadata.thumbnailUrl,
        durationSeconds = metadata.durationSeconds,
        publishedAtMs = metadata.publishedAtMs,
        embeddable = metadata.embeddable,
        madeForKids = metadata.madeForKids,
        isLive = metadata.isLive,
        metadataRefreshedAtMs = metadata.metadataRefreshedAtMs,
    )
}

private fun RadioStation.toSavedEntity(timestamp: Long) = SavedStationEntity(
    stationId = id, name = name, streamUrl = streamUrl, homepageUrl = homepageUrl,
    faviconUrl = faviconUrl, country = country, countryCode = countryCode, language = language,
    tagsJson = JSONArray(tags).toString(), codec = codec, bitrate = bitrate, votes = votes,
    isOnline = isOnline, lastCheckedAt = lastCheckedAt, isHls = isHls, savedAt = timestamp,
)

private fun RadioStation.toRecentEntity(timestamp: Long) = RecentStationEntity(
    stationId = id, name = name, streamUrl = streamUrl, homepageUrl = homepageUrl,
    faviconUrl = faviconUrl, country = country, countryCode = countryCode, language = language,
    tagsJson = JSONArray(tags).toString(), codec = codec, bitrate = bitrate, votes = votes,
    isOnline = isOnline, lastCheckedAt = lastCheckedAt, isHls = isHls, playedAt = timestamp,
)

private fun SavedStationEntity.toRadioStation() = stationFromEntity(
    stationId, name, streamUrl, homepageUrl, faviconUrl, country, countryCode, language,
    tagsJson, codec, bitrate, votes, isOnline, lastCheckedAt, isHls,
)

private fun RecentStationEntity.toRadioStation() = stationFromEntity(
    stationId, name, streamUrl, homepageUrl, faviconUrl, country, countryCode, language,
    tagsJson, codec, bitrate, votes, isOnline, lastCheckedAt, isHls,
)

private fun stationFromEntity(
    id: String,
    name: String,
    streamUrl: String,
    homepageUrl: String,
    faviconUrl: String,
    country: String,
    countryCode: String,
    language: String,
    tagsJson: String,
    codec: String,
    bitrate: Int,
    votes: Int,
    isOnline: Boolean,
    lastCheckedAt: String,
    isHls: Boolean,
) = RadioStation(
    id, name, streamUrl, homepageUrl, faviconUrl, country, countryCode, language,
    tags = runCatching {
        val array = JSONArray(tagsJson)
        List(array.length()) { array.optString(it) }.filter(String::isNotBlank)
    }.getOrDefault(emptyList()),
    codec, bitrate, votes, isOnline, lastCheckedAt, isHls,
)

private fun PodcastShow.toEntity(subscribed: Boolean, subscribedAt: Long, refreshedAt: Long) = PodcastShowEntity(
    feedUrl = feedUrl,
    catalogId = catalogId,
    title = title,
    author = author,
    description = description,
    artworkUrl = artworkUrl,
    websiteUrl = websiteUrl,
    genre = genre,
    country = country,
    subscribed = subscribed,
    subscribedAt = subscribedAt,
    lastRefreshedAt = refreshedAt,
)

private fun PodcastShowEntity.toPodcastShow() = PodcastShow(
    catalogId, title, author, description, feedUrl, artworkUrl, websiteUrl, genre, country, subscribed,
)

private fun PodcastEpisode.toEntity() = PodcastEpisodeEntity(
    episodeId, feedUrl, guid, title, showTitle, author, description, audioUrl, websiteUrl,
    artworkUrl, mimeType, publishedAt, durationMs, positionMs, completed,
)

private fun PodcastEpisodeEntity.toPodcastEpisode() = PodcastEpisode(
    episodeId, feedUrl, guid, title, showTitle, author, description, audioUrl, websiteUrl,
    artworkUrl, mimeType, publishedAt, durationMs, positionMs, completed,
)
