# OpenGroove web player

This is a desktop and mobile browser interface for **Home Music**. It uses
the same Navidrome account and library as Android. By default the Node process serves
only a local browser. [Hosted mode](#hosted-mode) also supports a dedicated
HTTPS origin behind a reverse proxy on the same machine.

![Preview library on desktop](../docs/web-preview/desktop.png)

[Phone layout](../docs/web-preview/mobile.png) · [Privacy](../PRIVACY.md#web-player)

## Start the player

Use Node 22 or later. There are no runtime packages to install. Run commands
from the repository root.

1. Set `HOME_MUSIC_DEFAULT_SERVER=https://music.example.org:9443` in the
   ignored root `local.properties`, replacing the example with your own server.
   Alternatively set the environment variable `OG_SERVER` for this process.
   Never include a login in the address. Only a trusted final HTTPS address
   or an explicit HTTP test server at 127.0.0.1 is accepted.
2. Run `node web/server.mjs`. On a Mac that needs an HTTPS proxy, run
   `web/start.command` in a terminal with the proxy environment configured.
   This selects a Node executable supporting `--use-env-proxy` and keeps local
   requests on loopback. Node 22.22.2 was tested.
3. Visit [the local player](http://127.0.0.1:8787/). Select **Connect**,
   check the server shown and use your regular playback account.
4. Click your account to sign out. Stop the process with Control-C.

To try just the preview without configuring a server, run
`OG_SERVER='' node web/server.mjs`. Use `PORT` to change the local port.
The preview has ten fictional records, original artwork and twelve eight-second
instrumental clips generated for this project. It never searches a provider for
those records.

## Listening

If your Navidrome account owns a playlist named **Kids**, the fox card
on Home opens its tracks. The yellow Play button starts the playlist in
one tap. The player reads the playlist again when you return to Home.
Manage it in Navidrome. Other listeners’ shared playlists with that name
are skipped. If a server omits the owner, the player accepts only a single
unambiguous match. **Play all** always starts the music queue. Open the
playlist to find **Watch** and **Listen** on paired songs. **Watch** pauses
music. Switching to **Listen** in the viewer keeps your position and continues
through the audio queue. Videos pause when the tab is hidden.

Open **Full screen** to use the available display. The player fills the
browser window if the browser declines native fullscreen. **Fit** shows
the entire frame, including lyrics. **Fill** covers the display and crops
the edges without stretching the picture. Rotate a phone sideways for a
wider view if the browser keeps its current orientation.

- Select an album cover for its track list. **Play album** replaces the
  queue. The adjacent button appends it. Select **View all** for album sort
  options and pagination.
- Type a title, artist or album into Search. Use the track menu for **Play
  next**, **Add to queue**, or **Add to playlist**. A new playlist created
  from this menu includes the selected track.
- In **Queue**, move or remove individual occurrences. Repeat cycles through
  off, all and one. Select the current title for an expanded player.
  Press `/` for Search or Space to toggle playback outside a control.
- Use the globe or the mobile menu for English, 简体中文 and 繁體中文.
- Likes, playlists created here, history and the queue are specific to this tab. Reloading
  or signing out clears them. Language persists. Android playlists and
  Navidrome favorites are independent.

## Kids videos

The optional player streams personal MP4s from a private directory. Navidrome
continues to supply the audio, playlist order and account permissions. Configure
`OG_VIDEO_DIR` in the server environment with an absolute path outside the
checkout, public directory and Navidrome library. Give the server identity
read access. Keep both the files and the mapping private.

Put a UTF-8 `videos.json` file next to the MP4s. Replace the example values
with the playlist owner's username and the exact audio entry IDs from the
authenticated OpenSubsonic `getPlaylist` response. Each entry must have a
unique ID. Use simple filenames containing ASCII letters, digits, dots,
underscores or hyphens, without a path. Use H.264/AAC MP4s and match their
timings to the audio. MP4 files with the index at the beginning and interleaved
audio and video start faster over mobile networks.

```json
{
  "owner": "listener",
  "videos": [
    { "id": "song-id", "file": "practice.mp4", "noLyricsFile": "stage.mp4" },
    { "id": "another-song-id", "file": "another.mp4" }
  ]
}
```

Only supply `noLyricsFile` for a synchronized second video without words.
This enables the **Lyrics on** and **Lyrics off** controls. Restart the
player after changing the mapping. An absent setting leaves audio playback
available. Files are never served by the static asset handler.

On Android, use the same trusted HTTPS origin for Navidrome and the web
player. Preserve `X-OpenGroove-Auth`, `X-OpenGroove-Video` and `Range` on
the two routes `/og-api/kids/videos` and `/og-api/video`. Omit authentication
headers and upstream query strings from logs. The first request validates
a salted OpenSubsonic login against the owner's Kids playlist. Its short-lived
video token only permits access to paired song IDs. Browsers use their
existing session cookie. Both clients request video directly from the player
and support byte ranges. Disabling videos needs no changes to Navidrome.

## Design and limits

The same-origin server calls the OpenSubsonic API using per-request tokens.
It requests MP3 at up to 192 kbps for playback, so the server needs working
transcoding for other formats. The browser receives a same-origin media URL and
can seek when the upstream supports byte ranges. Authentication credentials
remain in the Node process for the session. The application does not
persist private library audio or send the credentials to a third-party player.

This version covers the personal music library. Radio, podcasts, public
discovery and official video handoffs remain on Android. Background tab
behavior depends on the browser and device. The Node listener always binds
to IPv4 loopback. Keep that port off the router and LAN.

## Hosted mode

Run the server behind a trusted HTTPS proxy on the same computer. Keep
the existing Navidrome site as the fallback. Route the paths below directly
to Node, preserving the original Host including the external port. The
proxy must replace any incoming forwarded protocol and client IP headers.
The app requires HTTPS and the exact configured origin in hosted mode.

An example environment for a Windows task running under Local Service
with startup and failure restart enabled is shown below. Keep the actual
values outside Git. Run `node --env-file=host.env server.mjs` in the
deployed web directory with a supported Node LTS runtime.

```dotenv
OG_PUBLIC_ORIGIN=https://music.example.org:9443
OG_SERVER=https://music.example.org
OG_UPSTREAM_IPV4=192.168.1.20
PORT=18787
```

Here the router forwards TCP 9443 to Caddy on TCP 443. The optional
`OG_UPSTREAM_IPV4` points to Caddy on that computer. The player uses the
hostname in `OG_SERVER` for TLS verification and reaches Navidrome through
the existing `/rest/` route without going through the router again.

Insert this block inside the existing Caddy site before the default
Navidrome reverse proxy. Keep the existing certificate, renewal mechanism
and first-admin restrictions. Validate the candidate before activation and
retain a rollback copy of the previous configuration.

```caddyfile
@openGroove {
	header Host music.example.org:9443
	path / /index.html /app.js /icons.js /labels.js /library.js /style.css /logo.svg /art/* /audio/* /og-api/*
}
reverse_proxy @openGroove 127.0.0.1:18787 {
	header_up -Authorization
	header_up -Remote-User
	header_up X-Forwarded-For {remote_host}
}
```

The root opens the OpenGroove sign-in dialog. The public preview contains
only fictional metadata and original clips. The player uses `/og-api/`
and a Secure, HttpOnly, SameSite=Strict cookie scoped to that path.
Use a playback account and sign out on shared devices. The original
Navidrome interface remains at `/app/` and its native `/api/` stays
separate. Verify that a signed-out request to `/og-api/albums` returns
401, `/ping` still returns a dot and an authenticated OpenSubsonic ping
succeeds. Test playback and logout from an external browser.

## Checks

Run `node --test web/test/*.test.mjs` for the queue, catalog, session,
server, redirect, range and fixture checks. These tests run without a live
account. The optional browser test uses a synthetic local server and an
installed Chromium-family browser. It also requires FFmpeg with libx264 to
create a temporary silent test pattern. For example on macOS,

```sh
tools_dir="$(mktemp -d)"
npm install --prefix "$tools_dir" playwright-core@1.55.0
NODE_PATH="$tools_dir/node_modules" \
  CHROME_BIN="/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge" \
  node web/test/browser.mjs
```

For a live acceptance check, sign in on a trusted computer, open an album,
search for a known artist, play a track and confirm the elapsed time advances.
Sign out and confirm the preview replaces all private metadata. The source
tree contains no household address or playback credentials.
