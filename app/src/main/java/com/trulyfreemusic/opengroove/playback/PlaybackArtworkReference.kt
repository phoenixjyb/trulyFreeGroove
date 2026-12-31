package com.trulyfreemusic.opengroove.playback

import com.trulyfreemusic.opengroove.model.PlaybackMode

private val privateArtwork = Regex("^home-cover://[a-f0-9]{32}/[^/?#]+$")

internal fun playbackArtworkReference(mode: PlaybackMode, artwork: String): String =
    if (mode != PlaybackMode.HOME_LIBRARY || privateArtwork.matches(artwork)) artwork else ""
