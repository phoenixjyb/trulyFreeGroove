# Home Music validation on Android

## Repeatable local checks

Run these commands from the repository root with JDK 17, Android SDK 36,
Python 3, FFmpeg and ffprobe available.

```sh
./gradlew :app:testDebugUnitTest :shared:testDebugUnitTest :app:assembleDebug :app:lintDebug
python3 -m unittest server.tests.test_prepare_library
python3 -m server.tests.smoke_audio
```

Android tests cover token authentication, private LAN and remote HTTPS
addresses, saved account migration, pagination, opaque song IDs, HTTP redirect
rejection, byte ranges, redacted errors and queue restoration. Shared tests
check the Home Music playback policy alongside public providers and YouTube.
The Android app can be built with or without a preset server.

The Python checks cover path and overwrite safeguards, CUE parsing and
normalization. The smoke test decodes 17 generated or prepared audio files,
checks track durations and tags, verifies AAC and AIFF conversion, and checks
that the originals are unchanged. See the [format matrix](home-music-server.md)
for the separate Navidrome v0.64.2 indexing and streaming results.

## Emulator playback with generated audio

The Android emulator reached a temporary loopback Navidrome server through
an ADB reverse mapping.

Connection, album browsing, matching and empty search results were visually
inspected against the real temporary Navidrome API. The synthetic account was
entered through the UI; no password was added to source or screenshots.

“Play all” created a two-track queue. MediaSession reported PLAYING at 8 seconds,
then at 52 seconds after the app went to the background. PlaybackService was a
foreground media-playback service with a notification. A system media Next
command advanced to the FLAC-source second track and MediaSession remained
PLAYING without an error. The queue/player UI was visually inspected. Installing the final debug APK over
the test build restored the two-track queue, current FLAC-source item and
position in a paused state. The saved account also reloaded and browsed albums
across that restart.

The emulator's backup-excluded account file contained neither the synthetic
password nor the plain server URL. Its persisted two-track queue contained only
`home-music://` references, retained the second-track index and listening
position, and contained no authenticated stream URL or password. Disconnect
removed the synthetic credential file and cleared the MediaSession queue
(state NONE, size zero). The ADB mapping was removed and the temporary
Navidrome process was stopped; port 14533 no longer had a listener.

## Device checks

Remote HTTPS playback was also confirmed on a physical Android phone with a
private library. For each deployment, check playback over home Wi-Fi and a
mobile network, then verify lock-screen controls, interruptions and battery
restrictions on the intended phone. Test any APE or whole-CD material against
the actual server's FFmpeg installation.
