import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { once } from 'node:events';
import { mkdir, mkdtemp, rm, symlink, writeFile } from 'node:fs/promises';
import { createServer, request } from 'node:http';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { setTimeout as delay } from 'node:timers/promises';
import { createWebServer } from '../server.mjs';
import { navidromeOrigin } from '../server/navidrome.mjs';

const password = 'test password + 音楽';
const album = { id: 'album+1', name: 'Window Light', artist: 'Fixture', coverArt: 'cover', songCount: 1 };
const song = { id: 'song/1', title: 'First Track', albumId: album.id, duration: 12 };
const audioBytes = Buffer.from([1, 2, 3, 4, 5, 6]);

function subsonic(res, body = {}) {
  res.writeHead(200, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify({ 'subsonic-response': { status: 'ok', ...body } }));
}

function makeUpstream(kids = {}) {
  const requests = [];
  const server = createServer((req, res) => {
    const url = new URL(req.url, 'http://127.0.0.1');
    const params = Object.fromEntries(url.searchParams);
    const path = url.pathname;
    requests.push({ path, params, range: req.headers.range });
    if (path === '/redirect-target') {
      res.end('A redirect was followed');
      return;
    }
    if (params.u !== 'listener' || !params.s || params.p ||
        createHash('md5').update(password + params.s).digest('hex') !== params.t) {
      subsonic(res, { status: 'failed', error: { code: 40, message: 'Do not relay details ' + url.search } });
      return;
    }
    if (params.query === 'reset' && requests.filter(r=>r.params.query==='reset').length === 1) {
      req.socket.destroy();
      return;
    }
    if (path === '/subsonic/rest/ping.view') {
      subsonic(res);
    } else if (path === '/subsonic/rest/getPlaylists.view') {
      subsonic(res, { playlists: { playlist: kids.list } });
    } else if (path === '/subsonic/rest/getPlaylist.view') {
      subsonic(res, { playlist: kids.detail });
    } else if (path === '/subsonic/rest/getAlbumList2.view') {
      subsonic(res, { albumList2: { album: [{ ...album, path: 'private-path' }] } });
    } else if (path === '/subsonic/rest/getAlbum.view') {
      subsonic(res, { album: { ...album, song: [song, { id: 'video', isVideo: true }] } });
    } else if (path === '/subsonic/rest/search3.view') {
      subsonic(res, { searchResult3: params.query === 'empty' ? {} : { album: [album], song: [song] } });
    } else if (path === '/subsonic/rest/getCoverArt.view') {
      res.writeHead(200, { 'Content-Type': 'image/png', 'Content-Length': 3 });
      res.end(Buffer.from([1, 2, 3]));
    } else if (path === '/subsonic/rest/stream.view' && params.id === 'redirect') {
      res.writeHead(302, { Location: '/redirect-target' + url.search });
      res.end();
    } else if (path === '/subsonic/rest/stream.view' && params.id === 'unexpected') {
      res.writeHead(200, { 'Content-Type': 'text/html' });
      res.end('<script>this is not audio</script>');
    } else if (path === '/subsonic/rest/stream.view') {
      const start = req.headers.range === 'bytes=2-' ? 2 : 0;
      res.writeHead(start ? 206 : 200, {
        'Content-Type': 'audio/mpeg', 'Content-Length': audioBytes.length - start,
        'Accept-Ranges': 'bytes', 'Set-Cookie': 'private-cookie=hidden',
        ...(start ? { 'Content-Range': 'bytes 2-5/6' } : {}),
      });
      res.end(audioBytes.subarray(start));
    } else {
      res.writeHead(404);
      res.end();
    }
  });
  return { server, requests };
}

async function listen(server, t) {
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => new Promise(resolve => server.close(resolve)));
  return 'http://127.0.0.1:' + server.address().port;
}

async function fixture(t, options = {}) {
  const dir = await mkdtemp(join(tmpdir(), 'opengroove-web-'));
  t.after(() => rm(dir, { recursive: true, force: true }));
  const publicDirectory = join(dir, 'public');
  await mkdir(publicDirectory);
  await writeFile(join(publicDirectory, 'index.html'), '<h1>OpenGroove</h1>');
  await writeFile(join(publicDirectory, 'demo.mp3'), audioBytes);
  await writeFile(join(dir, 'hidden.html'), 'outside-public');
  await symlink(join(dir, 'hidden.html'), join(publicDirectory, 'outside.html'));
  const { server, requests } = makeUpstream(options.kids);
  const upstreamOrigin = await listen(server, t);
  const upstream = options.unconfigured ? '' : upstreamOrigin + '/subsonic';
  let videoDirectory;
  if (options.video) {
    videoDirectory = join(dir, 'private');
    await mkdir(videoDirectory);
    await writeFile(join(videoDirectory, 'videos.json'), JSON.stringify(options.video));
    await writeFile(join(videoDirectory, 'test.mp4'), audioBytes);
    await writeFile(join(videoDirectory, 'off.mp4'), Buffer.from([7, 8, 9]));
    await symlink(join(dir, 'hidden.html'), join(videoDirectory, 'link.mp4'));
  }
  const base = await listen(createWebServer({
    upstream, publicDirectory, videoDirectory, sessionDuration: options.sessionDuration,
  }), t);
  const get = (route, headers) => fetch(base + route, { headers });
  const post = (route, data, headers = {}) => fetch(base + route, {
    method: 'POST', headers: { Origin: base, 'Content-Type': 'application/json', ...headers }, body: JSON.stringify(data),
  });
  const logIn = async () => {
    const response = await post('/api/login', { username: 'listener', password });
    assert.equal(response.status, 200);
    const value = response.headers.get('set-cookie');
    assert.match(value, /^og_session=[\da-f]{64}; Max-Age=\d+; Path=\/; HttpOnly; SameSite=Strict$/);
    assert.deepEqual(await response.json(), { authenticated: true, username: 'listener' });
    return { Cookie: value.split(';')[0] };
  };
  return { base, get, post, logIn, requests, upstreamOrigin };
}

test('configured address requires HTTPS or literal loopback development origin', () => {
  assert.equal(navidromeOrigin('https://music.example.org:9443/subsonic/'), 'https://music.example.org:9443/subsonic');
  assert.equal(navidromeOrigin('http://127.0.0.1:4533/'), 'http://127.0.0.1:4533');
  assert.equal(navidromeOrigin(''), null);
  for (const value of ['http://192.168.1.10:4533', 'https://a:b@music.example.org', 'https://music.example.org/?token=secret', 'file:///tmp/music']) {
    assert.throws(() => navidromeOrigin(value), error => error.message.includes('OG_SERVER') && !error.message.includes(value));
  }
});

test('home page, demo audio ranges, no configuration and static file boundaries', async t => {
  const { get, post } = await fixture(t, { unconfigured: true });
  const html = await get('/');
  assert.equal(html.status, 200);
  assert.match(html.headers.get('content-security-policy'), /script-src 'self'/);
  assert.match(await html.text(), /OpenGroove/);
  assert.equal((await get('/outside.html')).status, 404);
  assert.equal((await get('/%2e%2e%2fhidden.html')).status, 404);
  const demo = await get('/demo.mp3', { Range: 'bytes=-2' });
  assert.equal(demo.status, 206);
  assert.equal(demo.headers.get('content-range'), 'bytes 4-5/6');
  assert.deepEqual(Buffer.from(await demo.arrayBuffer()), audioBytes.subarray(4));
  const invalidRange = await get('/demo.mp3', { Range: 'bytes=99-' });
  assert.equal(invalidRange.status, 416);
  assert.equal(invalidRange.headers.get('content-range'), 'bytes */6');
  assert.deepEqual(await (await get('/api/session')).json(), { authenticated: false, configured: false });
  assert.equal((await post('/api/login', { username: 'listener', password })).status, 503);
});

test('sign-in, account isolation and session revocation', async t => {
  const { get, post, logIn, requests, upstreamOrigin } = await fixture(t);
  assert.deepEqual(await (await get('/api/session')).json(), {
    authenticated: false, configured: true, server: upstreamOrigin,
  });
  for (const endpoint of ['/api/albums', '/api/album?id=album', '/api/search?q=track', '/api/stream?id=song', '/api/cover?id=cover']) {
    assert.equal((await get(endpoint)).status, 401);
  }
  assert.equal(requests.length, 0);
  const failed = await post('/api/login', { username: 'listener', password: 'wrong' });
  assert.equal(failed.status, 401);
  const message = await failed.text();
  assert.doesNotMatch(message, /wrong|Do not relay|t=/);

  const account = await logIn();
  const secondBrowser = await logIn();
  assert.notEqual(account.Cookie, secondBrowser.Cookie);
  assert.deepEqual(await (await get('/api/session', account)).json(), {
    authenticated: true, configured: true, server: upstreamOrigin, username: 'listener',
  });
  const loggedOut = await post('/api/logout', {}, account);
  assert.equal(loggedOut.status, 200);
  assert.match(loggedOut.headers.get('set-cookie'), /Max-Age=0/);
  assert.equal((await get('/api/albums', account)).status, 401);
  assert.equal((await get('/api/albums', secondBrowser)).status, 200);
  assert.equal(new Set(requests.map(entry => entry.params.s)).size, requests.length);
});

test('session expiry blocks later access to music', async t => {
  const { logIn, get } = await fixture(t, { sessionDuration: 40 });
  const account = await logIn();
  await delay(70);
  assert.equal((await get('/api/stream?id=song', account)).status, 401);
});

test('origin and host checks, sign-in body limits and rate limit', async t => {
  const { base, get, post, requests } = await fixture(t);
  // Fetch generates its own Host header, so check the server with HTTP directly.
  const blocked = await new Promise((resolve, reject) => {
    const req = request(base, { headers: { Host: 'other.example.org' } }, res => {
      res.resume();
      resolve(res.statusCode);
    });
    req.on('error', reject);
    req.end();
  });
  assert.equal(blocked, 403);
  assert.equal((await get('/api/session', { Origin: 'https://outside.example.org' })).status, 403);
  assert.equal((await get('/api/session', { 'Sec-Fetch-Site': 'same-site' })).status, 403);
  assert.equal((await post('/api/login', { username: 'listener', password }, { Origin: 'https://outside.example.org' })).status, 403);
  assert.equal((await post('/api/login', { username: 'listener', password }, { Origin: '' })).status, 403);
  assert.equal((await post('/api/login', { username: 'listener', password: 'x'.repeat(9_000) })).status, 413);
  assert.equal(requests.length, 0);
  for (let i = 0; i < 9; i++) {
    assert.equal((await post('/api/login', { username: 'listener', password: 'wrong' })).status, 401);
  }
  const response = await post('/api/login', { username: 'listener', password: 'wrong' });
  assert.equal(response.status, 429);
  assert.equal(response.headers.get('retry-after'), '60');
});

test('album, track and search metadata is narrowed to browser fields', async t => {
  const { get, logIn, requests } = await fixture(t);
  const account = await logIn();
  assert.deepEqual(await (await get('/api/albums?offset=30&size=12&type=alphabeticalByName', account)).json(), { albums: [album] });
  const { params: albumList } = requests.at(-1);
  assert.equal(albumList.offset, '30');
  assert.equal(albumList.size, '12');
  assert.equal(albumList.type, 'alphabeticalByName');
  assert.deepEqual(await (await get('/api/album?id=album%2B1', account)).json(), { album, songs: [song] });
  assert.equal(requests.at(-1).params.id, 'album+1');
  assert.deepEqual(await (await get('/api/search?q=%E9%9F%B3%E6%A5%BD&offset=2&size=20', account)).json(), { albums: [album], songs: [song] });
  assert.equal(requests.at(-1).params.query, '音楽');
  assert.equal(requests.at(-1).params.songOffset, '2');
  assert.deepEqual(await (await get('/api/search?q=empty', account)).json(), { albums: [], songs: [] });
  assert.equal((await get('/api/albums?offset=-1', account)).status, 400);
});

test('artwork and ranged media stay same-origin and reject upstream redirects and HTML', async t => {
  const { logIn, get, requests } = await fixture(t);
  const account = await logIn();
  const stream = await get('/api/stream?id=song%2F1', { ...account, Range: 'bytes=2-' });
  assert.equal(stream.status, 206);
  assert.equal(stream.headers.get('content-range'), 'bytes 2-5/6');
  assert.equal(stream.headers.get('content-type'), 'audio/mpeg');
  assert.equal(stream.headers.get('cache-control'), 'no-store');
  assert.equal(stream.headers.get('set-cookie'), null);
  assert.deepEqual(Buffer.from(await stream.arrayBuffer()), audioBytes.subarray(2));
  const { params, range } = requests.at(-1);
  assert.equal(params.id, 'song/1');
  assert.equal(params.format, 'mp3');
  assert.equal(params.maxBitRate, '192');
  assert.equal(range, 'bytes=2-');
  assert.equal((await get('/api/stream?id=song', { ...account, Range: 'bytes=0-1,2-4' })).status, 416);
  const art = await get('/api/cover?id=cover&size=480', account);
  assert.equal(art.headers.get('content-type'), 'image/png');
  assert.deepEqual(Buffer.from(await art.arrayBuffer()), Buffer.from([1, 2, 3]));
  assert.equal(requests.at(-1).params.size, '480');
  const redirect = await get('/api/stream?id=redirect', account);
  assert.equal(redirect.status, 502);
  assert.equal(redirect.headers.get('location'), null);
  assert.equal(requests.some(request => request.path === '/redirect-target'), false);
  assert.doesNotMatch(await redirect.text(), /t=|s=|redirect-target/);
  const html = await get('/api/stream?id=unexpected', account);
  assert.equal(html.status, 502);
  assert.doesNotMatch(await html.text(), /<script>/);
});

test('a reset before search headers gets one retry and a new token', async t => {
  const {logIn, get, requests} = await fixture(t);
  const account = await logIn();
  const result = await get('/api/search?q=reset', account);
  assert.equal(result.status, 200);
  const calls = requests.filter(r=>r.params.query==='reset');
  assert.equal(calls.length,2);
  assert.notEqual(calls[0].params.t,calls[1].params.t);
});

test('hosted player validates the TLS origin, isolates Navidrome routes and scopes its cookie', async t => {
  const origin = 'https://music.example.org:9443';
  for (const publicOrigin of ['http://music.example.org', origin + '/app', origin + '?key=bad', 'https://user:pw@host']) {
    assert.throws(() => createWebServer({ publicOrigin, upstream: origin }));
  }
  assert.throws(() => createWebServer({ publicOrigin: origin, upstream: '' }));
  const kids = { name: 'Kids', id: 'kids', owner: 'listener' };
  const upstream = await listen(makeUpstream({ list: [kids], detail: { ...kids, entry: [song] } }).server, t);
  const base = await listen(createWebServer({ upstream: upstream + '/subsonic', publicOrigin: origin }), t);
  const headers = { host: new URL(origin).host, 'x-forwarded-proto': 'https', 'x-forwarded-for': '192.0.2.1' };
  const call = (path, overrides = {}, post = false) => new Promise((resolve, reject) => {
    const req = request(base + path, {
      method: post ? 'POST' : 'GET',
      headers: { ...headers, ...(post ? { origin, 'content-type': 'application/json' } : {}), ...overrides },
    }, res => {
      let body = '';
      res.on('data', chunk => { body += chunk; });
      res.on('end', () => resolve({ status: res.statusCode, headers: res.headers, body }));
    });
    req.on('error', reject);
    req.end(post ? JSON.stringify({ username: 'listener', password }) : undefined);
  });
  assert.equal((await call('/')).status, 200);
  assert.equal((await call('/api/album')).status, 404);
  assert.equal((await call('/api/kids')).status, 404);
  assert.equal((await call('/og-api/kids')).status, 401);
  assert.equal((await call('/art/kids.webp')).headers['content-type'], 'image/webp');
  assert.equal((await call('/og-api/session', { host: 'localhost', 'x-forwarded-host': headers.host })).status, 403);
  assert.equal((await call('/og-api/session', { 'x-forwarded-proto': 'http' })).status, 403);
  assert.equal((await call('/og-api/login', { origin: 'https://music.example.org' }, true)).status, 403);
  assert.equal((await call('/og-api/login', { origin: '' }, true)).status, 403);
  assert.equal((await call('/og-api/albums')).status, 401);
  assert.deepEqual(JSON.parse((await call('/og-api/session')).body), {
    configured: true, server: origin, authenticated: false,
  });
  const login = await call('/og-api/login', {}, true);
  assert.equal(login.status, 200);
  const cookie = login.headers['set-cookie'][0];
  assert.match(cookie, /^__Secure-og_session=[a-f0-9]{64}; Max-Age=\d+; Path=\/og-api\/; Secure; HttpOnly; SameSite=Strict$/);
  const auth = { cookie: cookie.split(';')[0] };
  assert.equal((await call('/og-api/albums', auth)).status, 200);
  assert.deepEqual(JSON.parse((await call('/og-api/kids', auth)).body), { available: true, songs: [song] });
  assert.equal((await call('/og-api/stream?id=song', { ...auth, range: 'bytes=2-' })).status, 206);
  assert.equal((await call('/og-api/albums', { ...auth, 'sec-fetch-site': 'cross-site' })).status, 403);
  assert.equal((await call('/og-api/albums', { cookie: auth.cookie.replace('__Secure-', '') })).status, 401);
  const logout = await call('/og-api/logout', auth, true);
  assert.match(logout.headers['set-cookie'][0], /Max-Age=0; Path=\/og-api\/; Secure;/);
  assert.equal((await call('/og-api/albums', auth)).status, 401);
});

test('Kids requires a login, uses the owner playlist and preserves repeat entries without videos', async t => {
  const own = { name: 'kIDs', owner: 'Listener', id: 'server/+1' };
  const kids = {
    list: [{ ...own, owner: 'someone else', id: 'wrong' }, { ...own, name: 'Kids party' }, own],
    detail: {
      ...own,
      entry: [
        { ...song, path: 'private' }, { id: 'video', isVideo: true }, { id: 'clip', contentType: 'video/mp4' },
        { id: 'film', type: 'video' }, { id: 'two', contentType: 'audio/mp4' }, song,
      ],
    },
  };
  const { get, logIn, requests } = await fixture(t, { kids });
  assert.equal((await get('/api/kids')).status, 401);
  assert.equal(requests.length, 0);
  const auth = await logIn();
  const response = await get('/api/kids?id=wrong', auth);
  assert.deepEqual(await response.json(), { available: true, songs: [song, { id: 'two' }, song] });
  assert.equal(requests.at(-1).params.id, own.id);
  kids.detail.id = 'changed';
  assert.deepEqual(await (await get('/api/kids', auth)).json(), { available: false });
  kids.detail.id = own.id;
  kids.detail.owner = 'someone else';
  assert.deepEqual(await (await get('/api/kids', auth)).json(), { available: false });
});

test('Kids distinguishes missing, shared, ambiguous and empty playlists', async t => {
  const named = { name: 'Kids', id: 'a' };
  const kids = { list: [], detail: named };
  const { get, logIn } = await fixture(t, { kids });
  const auth = await logIn();
  for (const list of [[], [{ ...named, owner: 'another' }], [named, { ...named, id: 'b' }]]) {
    kids.list = list;
    assert.deepEqual(await (await get('/api/kids', auth)).json(), { available: false });
  }
  kids.list = [named];
  assert.deepEqual(await (await get('/api/kids', auth)).json(), { available: true, songs: [] });
});

function videoFixture() {
  const named = { id: 'kids', name: 'Kids', owner: 'listener' };
  return {
    kids: { list: [named], detail: { ...named, entry: [song, { id: 'mp3' }] } },
    video: { owner: 'listener', videos: [
      { id: song.id, file: 'test.mp4', noLyricsFile: 'off.mp4' },
      { id: 'other', file: 'test.mp4' },
    ] },
  };
}

test('Kids video is session and playlist scoped, supports ranges and lyric variants, and stops on logout', async t => {
  const options = videoFixture();
  const { get, logIn, post, base } = await fixture(t, options);
  const video = '/api/video?id=' + encodeURIComponent(song.id);
  assert.equal((await get(video)).status, 401);
  const auth = await logIn();
  assert.equal((await get(video, auth)).status, 404);
  const kids = await (await get('/api/kids', auth)).json();
  assert.deepEqual(kids.songs, [{ ...song, hasVideo: true, hasNoLyricsVideo: true }, { id: 'mp3' }]);
  for (const path of ['/test.mp4', '/videos.json', '/api/video?id=other', '/api/video?id=../test.mp4']) {
    assert.equal((await get(path, auth)).status, 404);
  }
  const range = await get(video, { ...auth, Range: 'bytes=1-3' });
  assert.equal(range.status, 206);
  assert.equal(range.headers.get('content-type'), 'video/mp4');
  assert.equal(range.headers.get('cache-control'), 'no-store');
  assert.equal(range.headers.get('content-range'), 'bytes 1-3/6');
  assert.deepEqual(Buffer.from(await range.arrayBuffer()), audioBytes.subarray(1, 4));
  const alternate = await get(video + '&lyrics=off', { ...auth, Range: 'bytes=-2' });
  assert.deepEqual([...new Uint8Array(await alternate.arrayBuffer())], [8, 9]);
  const head = await fetch(base + video, { method: 'HEAD', headers: auth });
  assert.equal(head.headers.get('content-length'), '6');
  assert.equal((await get(video, { ...auth, Range: 'bytes=6-' })).status, 416);
  assert.equal((await get(video, { ...auth, 'sec-fetch-site': 'cross-site' })).status, 403);
  options.kids.detail.entry = [];
  await get('/api/kids', auth);
  assert.equal((await get(video, auth)).status, 404);
  await post('/api/logout', {}, auth);
  assert.equal((await get(video, auth)).status, 401);
});

test('Android exchanges a salted login for a token that authorizes only the paired MP4s', async t => {
  const { get, requests } = await fixture(t, videoFixture());
  const path = '/og-api/kids/videos';
  const video = '/og-api/video?id=' + encodeURIComponent(song.id);
  assert.equal((await get(path)).status, 401);
  assert.equal(requests.length, 0);
  const s = 'ab'.repeat(16);
  const auth = pass => ({
    'X-OpenGroove-Auth': new URLSearchParams({
      u: 'listener', t: createHash('md5').update(pass + s).digest('hex'), s,
    }).toString(),
  });
  assert.equal((await get(path, auth('wrong'))).status, 401);
  const response = await get(path, auth(password));
  assert.equal(response.status, 200);
  assert.equal(response.headers.get('set-cookie'), null);
  const { ids, noLyricsIds, token } = await response.json();
  assert.deepEqual(ids, [song.id]);
  assert.deepEqual(noLyricsIds, [song.id]);
  assert.match(token, /^[0-9a-f]{64}$/);
  assert.equal(requests.at(-1).params.s, s);
  const header = { 'X-OpenGroove-Video': token };
  assert.equal((await get(video, header)).status, 200);
  assert.equal((await get(video + '&lyrics=off', { ...header, Range: 'bytes=0-' })).status, 206);
  assert.equal((await get('/api/video?id=other', header)).status, 404);
  assert.equal((await get('/api/albums', header)).status, 401);
  assert.equal((await get(video, { 'X-OpenGroove-Video': 'invalid' })).status, 401);
  assert.equal((await get(video + '&token=' + token)).status, 401);
});

test('other accounts, traversal, duplicate mappings and symlinks cannot expose private videos', async t => {
  for (const videos of [
    [{ id: song.id, file: '../test.mp4' }], [{ id: song.id, file: 'a.mp4:stream.mp4' }],
    [{ id: song.id, file: 'a.mp4' }, { id: song.id, file: 'b.mp4' }],
  ]) {
    await assert.rejects(fixture(t, { video: { owner: 'listener', videos } }), /Invalid private Kids/);
  }
  const other = videoFixture();
  other.video.owner = 'different';
  const site = await fixture(t, other);
  const auth = await site.logIn();
  const { songs } = await (await site.get('/api/kids', auth)).json();
  assert.equal(songs[0].hasVideo, undefined);
  assert.equal((await site.get('/api/video?id=song%2F1', auth)).status, 404);
  const linked = videoFixture();
  linked.video.videos[0].file = 'link.mp4';
  const { logIn, get } = await fixture(t, linked);
  const account = await logIn();
  await get('/api/kids', account);
  assert.equal((await get('/api/video?id=song%2F1', account)).status, 404);
});
