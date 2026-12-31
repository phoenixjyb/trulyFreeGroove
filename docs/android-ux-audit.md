# Android UI and UX audit

This is the baseline review. See [Android fixes and emulator results](android-refresh.md) for the updated build.

Reviewed the Android code at merged commit `f0e3059` and a fresh debug build
on an Android 16 emulator. The screenshots contain no personal account or
library. External DNS was unavailable during the walkthrough. A temporary
loopback-only mock Subsonic service supplied synthetic metadata and a generated
90-second test tone for the connected Home Music views.

## Findings

### P2 — Discovery exposes a technical network error

With the directory unreachable, Discover displayed an untranslated DNS
exception and no retry action. The same English exception appeared after the
interface was switched to Simplified Chinese. The [offline screenshot](android-audit/discover-offline.png)
and [Chinese screenshot](android-audit/discover-simplified-chinese.png) show
the result. `MainActivity.kt` renders the error message directly in the
Discover error card. Show a localized connection message and a Retry action,
while retaining technical detail in diagnostic logs.

### P2 — YouTube setup instructions target developers

In an unconfigured build, the
[YouTube page](android-audit/youtube-unconfigured.png) tells the user to add
a key to `local.properties`. An installed app user cannot edit that
build-time file. The external YouTube search remains available. Change the
screen copy to describe the available action and move builder instructions
to the developer documentation. See `YouTubeScreens.kt:159–165`.

### P2 — Home Music suggests remote listening is unavailable

The login page describes the collection as available on home Wi-Fi only.
The generic failure text also asks users to check home Wi-Fi, including when
they are using an HTTPS address remotely. This is confusing for a supported
and already used flow. See the [login screenshot](android-audit/home-login.png),
`HomeMusicScreen.kt:47` and `HomeMusicViewModel.kt:134–135`. Mention
home Wi-Fi and remote HTTPS, and give neutral network/server retry guidance.

### P2 — Home Music loses the password on a failed connection

Connect clears the password immediately, even if validation or the network
request fails. Users must type it again after a transient failure.
`HomeMusicScreen.kt:58` shows the clear. Preserve the entry in memory
through a failed attempt and clear it after a successful connection or an
explicit dismissal, while keeping it out of logs and backup.

### P2 — Home Music empty states do not match the user's context

An [empty search](android-audit/fixture-no-match.png) uses the same message
as an empty server library and asks the user to check the scan. Opening an
[empty album](android-audit/fixture-empty-album.png) leaves the previous album
list in state, making the combined albums-and-songs-empty test false, so no
empty-album explanation appears. See `HomeMusicScreen.kt:79–108` and
`HomeMusicViewModel.kt:77–81`. Provide separate no-results, empty-album
and empty-library copy.

### P2 — Back skips the album list

With an album open, Android Back was observed to close Home Music and return
to Library.
The visible Albums button can navigate back, but Back should follow the same
hierarchy. See `MainActivity.kt:733` and `HomeMusicScreen.kt:75–77`.
Return to the album list when an album is selected, then leave Home Music
on the next Back.

### P2 — Several screen-reader actions stay in English

After switching to Simplified Chinese, the emulator accessibility tree still
reported the Settings and Search icon descriptions in English. Several
player actions are also hard-coded in English, including previous/next,
shuffle and queue move/remove. See `MainActivity.kt:1081–1084` and
`MusicScreens.kt:149–153,239–253,307–315`. Localize action descriptions
with the same active app language as visible labels and exercise both Chinese
variants with TalkBack.

### P3 — “Up next” includes the current and previous queue entries

The [player](android-audit/fixture-playing.png) labels the full queue as
“Up next”, including the current track. After moving the current track down,
a track before it still appears in that section. Rename the section “Queue”
or separate the current and upcoming items.

## What worked in this pass

The five bottom navigation destinations opened and remained recognizable.
Library presented a clear first-playlist action and Home Music was prominent.
Podcast search had a clear initial empty state. Radio gave a plain directory
failure message. Interface switching from English to Simplified Chinese
updated visible navigation and most screen labels. At 1.5× font size, the
inspected Discover and Library views remained readable with no visible
clipping.

The app connected to the synthetic loopback fixture, displayed the album list
and album detail, returned two matching songs in search, and started the
generated tone. The Android media session reported PLAYING, the progress
advanced, and the player showed a pause control. Pausing showed “Paused” in
both the full and mini player. Reordering changed the displayed queue order.
The test exercises the client UI against a mock response, not the real
Navidrome server or a real collection.

## Coverage limits

The emulator could not reach external DNS. No real account or personal
library was used. The fixture accepts any test credentials and does not
validate server authentication or real collection content. Background and
lock-screen playback, TalkBack itself, Traditional Chinese, contrast
measurements, landscape and other phone sizes remain to be tested. The emulator's system UI
reported temporary startup stalls under host load. Those stalls are not
attributed to OpenGroove.
