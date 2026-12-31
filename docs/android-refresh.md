# Android follow-up

This update addresses the five P1 findings in the [original review](android-functional-audit.md).
The [original interface review](android-ux-audit.md) shows the screens before the changes.
The test library used synthetic metadata and a generated tone. The screenshots contain
no personal listening history.

## What changed

| Area | Behavior | Local evidence |
|---|---|---|
| Private library records | Android removes the Home Music source address when reading and rewriting legacy queues and when migrating playlist records. It uses account-scoped identifiers to load streams and covers. | Queue serialization and account mismatch tests, playlist cleanup checked with SQLite. |
| Startup | Opening Discover with a paused private queue leaves the library idle. Browsing starts when Home Music opens. The mini-player waits for playback before requesting missing covers. | A force-stop and launch restored four tracks. The mock server recorded zero requests in the next five seconds. Play resumed from the saved position. |
| Podcast timer | A countdown continues across podcast episodes and is canceled when leaving podcasts. The timer checks the current media type again before pausing. | Local timer tests cover transitions and expiry. |
| Saved videos | Expired YouTube details are cleared separately from saved links. An unavailable API leaves an official watch link and a remove action. Configured builds can refresh missing details. A late result cannot recreate a deleted bookmark. | Local expiry, update, removal and stale-result tests. Cleanup also runs as inexact, local WorkManager maintenance. |
| Podcast subscriptions | Background feed updates recheck the current subscription in the same database transaction as the metadata write. | A simulated late response after unsubscribe produced no metadata write. A foreground update preserved the latest subscription choice. |

## Listening experience

![Album grid, track list and paused player on the Android emulator](android-refresh/overview.jpg)

Home Music now has an adaptive album grid, featured album, track menu and cover art
in the player. Authenticated artwork requests use the current account. The app limits
the image size and keeps a bounded memory cache for the login. Missing covers use a
disc placeholder. The main controls, playback state, elapsed time and active queue row
are visible together in the full player.

- Back from an album returns to the previous list. A search with no matches and an
  album without playable tracks have separate messages. Connection errors offer Retry.
- Creating a playlist from a track writes the new playlist and track in one transaction.
  Duplicate names give feedback without replacing an existing playlist.
- Queue restoration retains up to 500 tracks around the current entry, including when
  the selected track is beyond the first 500. A saved position only applies to the same entry.
  A paused restore uses metadata for the duration until Media3 knows the stream duration.
- The shared playback button prepares an idle player on retry and restarts a finished episode.
  New controls and messages include English, Simplified Chinese and Traditional Chinese labels.

## Android 16 emulator

Phone layout at 393 dp · [Albums](android-refresh/albums-phone.png) ·
[Track list](android-refresh/album-detail-phone.png) ·
[Now playing](android-refresh/player-phone.png)

Wider layout · [Album grid](android-refresh/albums.png) ·
[Album detail](android-refresh/album-detail.png) ·
[Player and queue](android-refresh/player-playing.png) ·
[No matches](android-refresh/search-empty.png) ·
[Empty album](android-refresh/album-empty.png) ·
[Restored mini-player](android-refresh/restored-paused.png)

Creating a [playlist from a song](android-refresh/new-playlist.png) retained its
first track and cover. Trying the same name again showed an [inline warning](android-refresh/duplicate-name.png)
and left the original playlist intact.

Back returned from search to the featured album grid with zero additional
requests recorded by the fixture. The paused mini-player can pick up a cover
loaded by the album grid without sending its own request.

The test server provided nine albums, including Chinese metadata and an empty album.
The emulator reported active playback with a four-track queue. In a restart check,
the saved 21.680-second position resumed at 21.693 seconds. A second check caught
and verified the progress bar fix at 40.5 seconds into a 90-second track. The
Discover error shown in the restart screenshot came from unavailable public DNS
on the emulator.

## Checks and remaining work

Run from the repository root with JDK 17 and the Android SDK configured.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :shared:testDebugUnitTest :app:lintDebug
```

The debug build passed, with 60 Android and 17 shared tests passing and no Android lint
findings. Gradle still reports compatibility warnings about Android Gradle Plugin
8.5.2 with the current Kotlin plugin and compile SDK 36. Build tooling is unchanged.
The checks cover local code and emulator behavior. They do not establish
physical phone playback, sustained lock-screen behavior, live YouTube API recovery,
or the timing of background jobs on a phone.

The original review also identified radio pagination, podcast feeds containing both
audio and video, and loss of the music queue when switching sources. Those remain
open. Editing a saved connection without disconnecting and a full accessibility
review are still pending. The web player remains local. All 13 web tests passed. Its
queue and playlists reset when you reload or sign out.
