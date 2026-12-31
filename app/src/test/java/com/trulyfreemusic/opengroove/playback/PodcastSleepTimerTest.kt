package com.trulyfreemusic.opengroove.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastSleepTimerTest {
    @Test fun timerRemainsArmedThroughAnEpisodeAdvance() {
        val timer = PodcastSleepTimer()
        assertTrue(timer.set(30_000L, 10_000L, isPodcast = true))
        assertFalse(timer.onMediaChanged(isPodcast = true))
        assertEquals(40_000L, timer.endAtMs)
        assertTrue(timer.expire(isPodcast = true))
        assertEquals(0L, timer.endAtMs)
        assertFalse(timer.expire(isPodcast = true))
    }

    @Test fun switchingAwayClearsTheCountdownBeforeReturningToPodcasts() {
        val timer = PodcastSleepTimer()
        assertTrue(timer.set(30_000L, 10_000L, isPodcast = true))
        assertTrue(timer.onMediaChanged(isPodcast = false))
        assertEquals(0L, timer.endAtMs)
        assertFalse(timer.onMediaChanged(isPodcast = true))
        assertFalse(timer.expire(isPodcast = true))
    }

    @Test fun armingOrExpiringRequiresAnActivePodcast() {
        val timer = PodcastSleepTimer()
        assertFalse(timer.set(30_000L, 10_000L, isPodcast = false))
        assertEquals(0L, timer.endAtMs)
        assertTrue(timer.set(30_000L, 10_000L, isPodcast = true))
        assertFalse(timer.expire(isPodcast = false))
        assertEquals(0L, timer.endAtMs)
    }

    @Test fun timerCanBeCancelledAndRejectsOverflowingDurations() {
        val timer = PodcastSleepTimer()
        assertTrue(timer.set(30_000L, 10_000L, isPodcast = true))
        assertFalse(timer.set(0L, 10_000L, isPodcast = true))
        assertEquals(0L, timer.endAtMs)
        assertFalse(timer.set(Long.MAX_VALUE, 10_000L, isPodcast = true))
        assertEquals(0L, timer.endAtMs)
    }
}
