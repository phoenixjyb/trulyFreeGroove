# OpenGroove

OpenGroove is an Android and iOS music, internet-radio, and podcast project designed around a simple rule: media is played in-app only from a provider, broadcaster, or publisher URL intended for that playback. Major commercial music platforms are opened through their official app or website.

This repository now contains the existing Android app, a native SwiftUI iOS counterpart, and a Kotlin Multiplatform `shared` module for domain models and the playback-policy boundary. New product behavior should be added to the shared contract first and then completed against both platform gates in [docs/feature-parity.md](docs/feature-parity.md).

## What works

- Search and stream public-domain and Creative Commons audio from Wikimedia Commons without an API key.
- Optionally expand search with Creative Commons music from Jamendo.
- Filter discovery by English, Chinese, or Cantonese. Cantonese catalog matching is explicitly heuristic because Jamendo exposes `zh` but not a separate Cantonese language code.
- See the provider, source page, and license for every playable result.
- Search YouTube Music, YouTube, Spotify, QQ Music, or NetEase Cloud Music through their official web/app experience.
- Optionally search embeddable YouTube music videos and watch them without leaving the Android app through YouTube's visible official IFrame player.
- Fall back to an official browser-backed YouTube tab when YouTube requires account or bot verification; the tab shares the browser's sign-in state and has an integrated return control.
- Save YouTube video references locally; cached title, channel, thumbnail, and availability metadata is refreshed or removed within 30 days.
- Create local playlists and add or remove tracks.
- On Android and iOS, play a whole playlist, add a licensed track next or at the end, reorder or remove queued tracks, and use shuffle, repeat-all, or repeat-one. The active music queue, current item, position and playback modes are restored after the player is recreated.
- Keep playlists, saved/recent stations, podcast subscriptions, episodes, and playback progress in a Room database. Existing preference-backed playlists and radio data migrate automatically once.
- Play, pause, and seek within an authorized Jamendo stream.
- Search internet radio stations by name, browse by country, genre, or category, and filter out stations reported as broken.
- On Android and iOS, open directory-backed Chinese radio shortcuts for 中国大陆, 香港粤语, 台湾省, or 全球中文, and filter stations by Chinese or Cantonese language metadata. The product label 台湾省 maps to Radio Browser's required `TW` directory code.
- Save favorite stations locally, revisit recently played stations, and use a dedicated internet-radio player with previous/next station switching.
- Continue playback in the background with Android media controls, lock-screen metadata, audio-focus handling, and safe headphone-disconnect behavior.
- See whether Radio Browser considered a station online and when it last checked the stream; this does not claim the programme itself is live.
- Follow the phone's light or dark appearance throughout the app.
- On Android and iOS, switch the app interface between EN, 简中, and 繁中. The choice persists independently from music, podcast, and radio content-language filters; a fresh install follows the phone language.
- Search for podcasts through Apple's public catalog using English, mainland-Chinese, or Hong Kong storefront scopes; Apple supplies discovery metadata, not episode audio.
- Add a publisher RSS/Atom feed directly, browse its episodes, subscribe locally, stream from publisher enclosure URLs, and resume from the saved listening position.
- Open a dedicated podcast player, build an episode queue, jump between or remove queued episodes, choose 0.75×–2× playback speed, and set a service-owned 15–60 minute sleep timer.
- Refresh subscribed feed metadata automatically on an inexact, system-controlled cadence: Android uses a roughly 12-hour WorkManager job, while iOS requests an opportunistic BGAppRefresh task no earlier than about 12 hours.
- Use a searchable Unplayed inbox across subscriptions, search within a show's episodes, and mark episodes played or unplayed without downloading audio.

The app intentionally has no YouTube downloader, stream extractor, hidden player, podcast downloader, or offline audio cache.

## Home Music (Android)

Open **Library → Home Music** and enter your Navidrome server URL, playback
username, and password. Use a private IPv4 address on home Wi-Fi or an HTTPS
hostname for access away from home. Browse album covers or search by title or
artist. Open an album and choose **Play all**, or use a song’s **…** menu
to play it next, add it to the queue, or save it to a playlist. Back returns
from the album to the previous results. Shuffle, repeat,
reordering, queue restoration, background audio and system media controls use
the existing Android Media3 service. Disconnect clears credentials and stops an
active queue containing Home Music. Reconnecting with a different account does
not grant access to saved references from the previous account.

After connecting, tap **Kids** on Discover or in Home Music to open your
Navidrome playlist named Kids. Its Play button starts the queue directly.
The signed-in web player also offers this shortcut on Home. For songs
paired with a [private MP4](web/README.md#kids-videos), choose **Watch**
for video or **Listen** for the audio queue. From the video, **Listen**
continues the song from the current position. In full screen, **Fit**
keeps the entire picture and **Fill** crops the edges to cover the screen.
Switch back to Fit to see lyrics near the edges. Play all and the shortcut
remain audio-only. Standalone Navidrome works without the video add-on.

Credentials are encrypted with Android Keystore and excluded from backup.
Saved queues contain opaque library references, never authenticated URLs.
The app restores up to 500 tracks around the current song. A restored private
queue waits for Play before loading audio.
Use HTTP only on trusted home Wi-Fi. For remote streaming, enter the final
HTTPS URL with a certificate the phone trusts. With the hosted web player, the same
address opens OpenGroove in a browser. Navidrome remains at `/app/`. The app does not cache audio offline.

Personal Android builds can prefill the editable address by setting
`HOME_MUSIC_DEFAULT_SERVER=https://music.example.org:9443` in the ignored
`local.properties` file. To move an existing server, set
`HOME_MUSIC_PREVIOUS_SERVER` to its exact former HTTPS origin as well.
Only do this for the same trusted library and operator. The app reuses saved
credentials and queue references for the matching account at the new address.
These addresses are visible in the APK. Never include credentials in them.

The selected server is **Navidrome**, accessed through OpenSubsonic. MP3 output
from server-side FFmpeg provides a consistent Android stream for MP3, FLAC,
WAV, AAC/ALAC-in-M4A, Ogg Vorbis, Opus, WMA and APE sources. AAC and
AIFF have normalization commands; APE is supported by the preparation path but
awaits a fixture-based playback check. Whole-CD images with CUE sheets need separate tagged
tracks prepared without changing originals. See [server preparation, format
policy and Windows handoff](docs/home-music-server.md). Real collection paths
are configured on the server. Generated fixtures are available for testing.
Home Music is available on Android. iPhone users can use Navidrome in a browser.

## Home Music web player

Run `node web/server.mjs` from the repository root with Node 22 or later.
Open [OpenGroove on this computer](http://127.0.0.1:8787) and use the original
preview clips, or choose **Connect** to sign in to the configured Navidrome
library. The player reads `OG_SERVER` or the ignored Android setting
`HOME_MUSIC_DEFAULT_SERVER`. See the [web player guide](web/README.md)
for configuration, the proxy-aware launcher, tests and session limits.
[Hosted mode](web/README.md#hosted-mode) supports a shared HTTPS address
for web and Android without changing the Android endpoint.

## Podcasts

Apple's Search API is used only to locate a show's public feed and official catalog page. OpenGroove does not play or cache Apple preview media and does not reuse Apple search-result artwork. After a show is opened, its publisher-controlled RSS or Atom feed supplies the description, artwork, episodes, and public audio enclosure URLs.

The language controls choose a discovery storefront: US for English/all, mainland China for Chinese, and Hong Kong for Cantonese. They improve regional discovery but do not assert that every returned episode uses that language. A publisher feed URL can always be added manually.

Subscribing and saving progress are local database operations. They do not download an episode. Podcast streams remain under the publisher's control and may change, require authentication, contain advertising, or become unavailable. Users should follow each publisher's terms.

Automatic refresh is deliberately inexact and metadata-only. Android schedules one unique periodic job; iOS asks the system for an opportunistic background-app refresh. Power-saving modes and platform scheduling may defer either path. A failed publisher feed is skipped until the next cycle so other subscriptions still refresh. No episode enclosure is opened by the background worker.

## Internet radio

Radio discovery uses the community-run [Radio Browser](https://www.radio-browser.info/) directory. Station entries include their resolved public stream URL, country, language, tags, codec, and bitrate. OpenGroove reports station plays through Radio Browser's click endpoint and never records or downloads a stream.

Some legacy stations still publish HTTP-only streams, so Android cleartext playback is enabled for radio compatibility. OpenGroove sends its own directory and catalog requests over HTTPS and does not transmit account credentials.

Radio Browser indexes public station URLs but does not grant rights to rebroadcast or record them. OpenGroove acts as a tuner: streams remain under each station's control and can disappear or be geographically restricted.

"Online when checked" means Radio Browser recently reached the stream. "Streaming" means the current phone player is receiving it. Neither label proves that a presenter or event is live; verified programme metadata will require a broadcaster-backed schedule provider.

## Privacy

OpenGroove has no developer-operated account service, advertising SDK, or analytics. Optional Home Music uses an account on your own server. Playlists, saved stations, recent stations, podcast subscriptions, episode metadata, and playback progress are kept on the device. Search terms and normal network metadata are sent only to the selected catalog/directory or to an official external platform opened by the user. See [PRIVACY.md](PRIVACY.md).

## Build

Requirements: JDK 17 and Android SDK 36.

1. Create a Jamendo developer application at <https://devportal.jamendo.com/> if you want the optional Jamendo catalog.
2. To enable Android YouTube search, create a Google Cloud project, enable YouTube Data API v3, and create an API key restricted to:
   - Android application ID `com.trulyfreemusic.opengroove` and the signing certificate SHA-1 shown by `./gradlew signingReport`;
   - YouTube Data API v3 only.
3. Put either optional credential in your untracked `local.properties` file:

   ```properties
   JAMENDO_CLIENT_ID=your_client_id
   YOUTUBE_API_KEY=your_android_restricted_api_key
   ```

4. Build the debug APK:

   ```bash
   ./gradlew assembleDebug
   ```

Both credentials are optional. Without them, the app still searches and streams license-explicit audio from Wikimedia Commons and retains the official external YouTube handoff. No third-party test credential is bundled.

## Cross-platform verification

On a Mac with JDK 17, Android SDK 36, full Xcode, and XcodeGen installed, run the complete Android and iOS verification gate with one command:

```bash
./scripts/verify-all.sh
```

The script runs the Android unit tests, debug APK build, and lint, then generates the Xcode project and runs the iOS unit tests on an available iPhone simulator. Use `./scripts/verify-all.sh android` or `./scripts/verify-all.sh ios` to run one platform gate. GitHub Actions is owner-paused for cost. Run these checks locally; do not enable, trigger, rerun, or push changes that would start workflows until the owner resumes GitHub CI.

## iOS development

The iOS source is under `iosApp`. It mirrors the Android use cases with native SwiftUI/AVPlayer adapters: licensed Wikimedia discovery and optional Jamendo, official music-platform handoffs, local playlists, Radio Browser discovery/saved/recent lists, Apple podcast discovery plus publisher RSS/Atom feeds, subscriptions and Unplayed inbox, queue/resume/speed/sleep controls, background audio and system commands. See [docs/feature-parity.md](docs/feature-parity.md) for the separate simulator and physical-device gates.

Full Xcode and XcodeGen are required to generate and build the iPhone application. See [iosApp/README.md](iosApp/README.md). The Swift source and radio core can still be type-checked and smoke-tested with Apple Command Line Tools, but that is not an iPhone build or physical-device acceptance.

## Provider contract

`Track.isDirectPlaybackAllowed()` is the fail-closed playback boundary. A public catalog stream must:

- be marked `DIRECT_AUTHORIZED` by its provider adapter;
- use HTTPS; and
- include a license URL.

Private Home Music tracks use a distinct `HOME_LIBRARY` policy. The Android service resolves an opaque `home-music://accountKey/id` reference through the configured server and matching account at read time.

YouTube audiovisual content is never represented as a direct `Track` stream. Android's optional YouTube Watch screen uses the visible official IFrame player and stops when that screen or app is no longer visible. YouTube Music, Spotify, and similar services remain `EXTERNAL_ONLY` unless their official SDK and current terms explicitly grant in-app playback for the intended use. Non-commercial distribution does not waive copyright or provider terms.

## Before sharing the APK

- Register your own Jamendo client ID and review its current API terms.
- Add a privacy notice if analytics, accounts, or cloud sync are introduced.
- Re-check each provider's current branding, attribution, caching, and playback requirements.
- Do not assume that a search result is public-domain; preserve the displayed per-track license and attribution.
