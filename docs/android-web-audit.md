# OpenGroove Android and web review

**Baseline** `f0e3059` on main, including the Android Home Music merge.
The review covers Android and the playback contracts it uses. iOS is on hold.
This report describes the original Android build and the new local web player.
See the [Android fixes and emulator results](android-refresh.md) for the follow-up.

[Functional findings with source links](android-functional-audit.md) ·
[Interface findings with emulator screenshots](android-ux-audit.md) ·
[Web player guide](../web/README.md)

## Original recommendations

The functional audit has 12 priority findings. Five are P1 because they
affect privacy, saved user choices or control of the active player. The UI
review includes overlapping symptoms, so its findings should not be added to
that count.

| Order | Work | Completion check |
|---|---|---|
| 1 | Protect the saved home server address and defer browsing until Home Music opens. | Upgrade a populated queue, inspect its serialized form and capture requests on a cold launch. A prior login must still play the intended track. |
| 2 | Keep podcast timers and background refresh from overriding later user actions. | Switch to music before the timer fires and unsubscribe during a delayed feed refresh. Music keeps playing and the subscription stays removed. |
| 3 | Separate YouTube bookmark intent from expiring provider data. | Simulate offline and quota failures during renewal. Respect provider retention requirements and recover eligible references on reconnect. |
| 4 | Fix wrong-item restoration, podcast enclosure choice and radio paging. | Restore item 501, parse an audio-plus-video feed and advance past a partially filtered directory page. |
| 5 | Make Home Music easier to recover and navigate. | Distinguish no matches, an empty album and a server failure. Back returns to the prior list. An HTTPS listener can retry without losing the queue. |
| 6 | Finish localization, accessibility and playlist handling. | Verify the selected song survives new-playlist creation, all interactive descriptions match the chosen language, and offline discovery offers a retry. |

## UI priorities

The Android player now makes play and pause visible. Keep elapsed time,
the active row and the pause control together. The queue heading should
describe the entire queue when previous tracks remain visible. The Home
Music collection is harder to scan because all albums use the same generic
disc icon. Add lazy-loaded cover thumbnails with a stable fallback. Keep
cover requests scoped to the signed-in server and keep authenticated URLs
out of persisted tracks.

The web player uses artwork, distinct empty states and a persistent playback
bar. Its biggest usability limitation is that a reload clears the queue,
history, likes and playlists. Make an explicit retention decision before
promising persistent library management on shared computers. The next
web checks should cover larger collections, VoiceOver, browser suspension
and a real mobile browser.

## Baseline evidence and limits

- Android debug build and lint passed. 42 Android and 17 shared unit tests
  passed. Four additional offline probes reproduced the queue URL, 501-item
  queue, radio paging and podcast enclosure issues. Other findings are
  marked by evidence in the two linked reports.
- An Android 16 emulator exercised the five destinations, offline behavior,
  Simplified Chinese, larger type and a synthetic Home Music server. It
  played a generated tone and exercised pause and queue reordering. It
  could not resolve public providers. No new physical phone test was run.
- Thirteen web tests passed. An automated Edge walkthrough exercised widths
  of 320, 390, 630, 896 and 1440 pixels, language switching, login failure,
  account changes, playback, playlist creation, queue edits and logout.
- A separate muted browser session reached the configured HTTPS Navidrome
  library, loaded album details, returned song matches and advanced the
  playback clock beyond two seconds. Sign-out returned to the preview.
  This confirms media delivery and browser playback state. Audible quality,
  sustained streaming and public hosting of this new client remain untested.
