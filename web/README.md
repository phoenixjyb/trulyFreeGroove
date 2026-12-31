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
