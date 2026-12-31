# OpenGroove privacy notice

OpenGroove is a personal music discovery, internet-radio, and podcast app.

## Data kept on the device

The app stores playlists, saved and recently played radio stations, podcast subscriptions, cached episode metadata, listening progress and played/unplayed state, saved YouTube video references, and player metadata in a local Room database on the Android device. Existing playlist and radio preferences are copied into that database once. Saved YouTube links remain until you remove them. The app stops displaying cached YouTube metadata after 30 days. It clears expired fields on launch, while the saved list is active and through periodic local cleanup. Android may defer background work. You can retry a failed metadata refresh or open the original link. OpenGroove does not operate an account or synchronization service and does not send this library to the developer.

## Optional Home Music

Home Music connects Android to the Navidrome address you choose. Personal builds
can prefill an address and map an exact former server address to its replacement.
In that case the app uses the saved login at the replacement address. For remote
access, the app uses HTTPS with Android's standard certificate checks. The
server URL, username and password are encrypted with an
Android Keystore key and stored in the app's backup-excluded private directory.
Disconnect deletes that saved configuration. The app stores titles,
artists, albums and opaque account, song and cover identifiers in saved
queues and playlists. It removes the old Home Music source address when it
loads a queue or updates the playlist database at startup. These records
exclude passwords and authenticated URLs. Android backups may include
listening metadata and older snapshots. Server addresses configured at
build time are visible in the APK.

Your server receives album requests, search terms, token authentication and audio
requests, and may retain its own logs or listening records. An HTTPS proxy you
configure for remote access also receives these requests and can keep its own logs.
OpenGroove does not send this information to the developer. HTTP on home Wi-Fi
is unencrypted, including metadata, token authentication and audio; use a dedicated
music password on a trusted LAN, or trusted HTTPS. Token authentication avoids
sending the raw password but does not make HTTP confidential. No collection is
uploaded, no audio is cached offline, and no public sharing endpoint is created.
Android requests the album list when you open Home Music. Tapping the Kids
shortcut requests the playlist names and the matching playlist’s tracks.
The signed-in web player requests them when it opens Home. Restoring a
paused private queue on the main screen does not start streaming. Opening
an album or the full player, or starting playback, can request cover images.
Private covers are kept in memory for the current login. Audio continues
through the foreground playback service after you leave the screen.

## Optional Kids videos

The library operator can pair personal MP4 files with specific tracks in
one account’s Kids playlist. The files stay on the operator’s server.
Opening Kids on Android checks video availability at the same HTTPS origin
using the Navidrome username and a salted authentication token. Watch requests
a new video token scoped to the matching tracks. The player keeps it in memory
for up to 30 minutes. The web player uses the existing signed-in session.
Video requests include the song identifier, the selected version and byte
ranges used to seek. The app does not save videos for offline use.
Video pauses when you leave the app or hide the browser tab. Switching to
Listen uses the usual audio queue and background playback behavior.

## Web player

The player can run on your computer or on the library operator’s Windows
server behind HTTPS. Anyone who can reach the player can open the fictional
preview library. Private albums, search, artwork and streams require sign-in.
When you sign in, the player receives your Navidrome username and password
through the local connection or the operator’s HTTPS proxy. It holds them in
server memory for up to eight hours to generate Navidrome authentication
tokens. Sign-out ends that session. Stopping the server clears all sessions.
The browser receives an HTTP-only session cookie and stores the interface
language in local storage. Hosted cookies require HTTPS. The hosted player
uses the client IP address for short-lived sign-in rate limiting.

The configured server receives authenticated requests for metadata, search,
artwork and audio. An active browser session loads the library when you open
the player. The web app keeps the queue, likes, recent tracks and playlists in
the tab until you sign out or reload. It does not synchronize those lists
with Android or write audio to an offline library. On shared computers, sign
out before leaving and decline password saving in the browser.

## Network requests

OpenGroove contacts Wikimedia Commons, an optionally configured Jamendo account, Radio Browser, and Apple's public podcast Search API to perform searches and obtain provider-controlled media or directory metadata. When configured by the person building the app, Android YouTube searches contact YouTube Data API v3 and send the search terms plus the app package and signing-certificate identity required for an Android-restricted API key. When a podcast is opened or refreshed, OpenGroove contacts its publisher RSS/Atom host. Subscribed feeds are also refreshed automatically about every 12 hours through Android WorkManager while network and battery constraints permit. Those services receive the normal information needed for an internet request, such as the device IP address, request time, app user-agent, and applicable search terms. Their own privacy policies apply.

Opening the in-app YouTube Watch screen loads YouTube's official embedded player. YouTube receives the app identity/referrer and the normal data required to render the player, enforce availability and account restrictions, prevent abuse, and serve any applicable advertising. The player does not autoplay; loading its thumbnail and controls may still contact YouTube before the user presses Play. YouTube's privacy policy and terms apply.

If YouTube requires sign-in or bot verification, the user can choose the signed-in browser fallback. It opens the official YouTube watch page in an Android Custom Tab, which uses the selected browser's existing cookies, account state, privacy settings, and history behavior. OpenGroove cannot read or copy those browser cookies.

When a user opens YouTube Music, YouTube, Spotify, QQ Music, NetEase Cloud Music, a station or podcast website, a source page, or a license page, that destination handles the visit under its own privacy policy.

## Playback

Audio is streamed from the provider, broadcaster, or podcast publisher that supplied the media URL. OpenGroove does not proxy, record, redistribute, upload, or download radio and podcast streams. Automatic podcast refresh reads feed metadata only and does not request episode audio enclosures. Android system media controls may display the current title, station or episode, and publisher artwork while playback is active.

YouTube playback is audiovisual and remains inside YouTube's visible official player. OpenGroove does not extract a YouTube audio or video URL, cache media, remove player controls or advertising, or continue YouTube playback while the player screen or app is hidden.

## Analytics and advertising

The app includes no advertising SDK and no developer-operated analytics or crash-reporting service.

This notice must be reviewed if accounts, cloud synchronization, analytics, crash reporting, or offline media downloads are introduced.
