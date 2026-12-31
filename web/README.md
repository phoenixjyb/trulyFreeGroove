# OpenGroove web player

This is a desktop and mobile browser interface for **Home Music**. It uses
the same Navidrome account and library as Android. The browser client is
local to the computer running the Node process. It does not replace
Navidrome's public web interface or expose a listening port on the LAN.

![Preview library on desktop](../docs/web-preview/desktop.png)

[Phone layout](../docs/web-preview/mobile.png) · [Privacy](../PRIVACY.md#local-web-player)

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
- Likes, playlists, history and the queue are specific to this tab. Reloading
  or signing out clears them. Language persists. Android playlists and
  Navidrome favorites are independent.

## Design and limits

The same-origin server calls the OpenSubsonic API using per-request tokens.
It requests MP3 at up to 192 kbps for playback, so the server needs working
transcoding for other formats. The browser receives a local media URL and
can seek when the upstream supports byte ranges. Authentication credentials
remain in the local process for the session. The application does not
persist private library audio or send the credentials to a third-party player.

This version covers the personal music library. Radio, podcasts, public
discovery and official video handoffs remain on Android. Background tab
behavior depends on the browser and device. The local server enforces a
loopback Host and matching request origin. Do not expose it with a router
rule. A shared deployment needs its own reviewed HTTPS origin, secure cookie
settings, session handling, trusted proxy configuration and access controls.

## Checks

Run `node --test web/test/*.test.mjs` for the queue, catalog, session,
server, redirect, range and fixture checks. These tests run without a live
account. The optional browser test uses a synthetic local server and an
installed Chromium-family browser. For example on macOS,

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
