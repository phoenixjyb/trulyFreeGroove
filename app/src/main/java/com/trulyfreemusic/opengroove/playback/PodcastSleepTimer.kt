package com.trulyfreemusic.opengroove.playback

/** Tracks a countdown for the uninterrupted span of podcast playback, including episode advances. */
internal class PodcastSleepTimer {
    var endAtMs: Long = 0L
        private set

    fun set(durationMs: Long, nowMs: Long, isPodcast: Boolean): Boolean {
        endAtMs = if (isPodcast && durationMs in 1L..(Long.MAX_VALUE - nowMs)) nowMs + durationMs else 0L
        return endAtMs != 0L
    }

    fun onMediaChanged(isPodcast: Boolean): Boolean {
        if (isPodcast || endAtMs == 0L) return false
        clear()
        return true
    }

    fun expire(isPodcast: Boolean): Boolean {
        val shouldPause = endAtMs != 0L && isPodcast
        clear()
        return shouldPause
    }

    fun clear() {
        endAtMs = 0L
    }
}
