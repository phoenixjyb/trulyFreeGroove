import { randomBytes } from 'node:crypto';
import { readFileSync, realpathSync } from 'node:fs';
import { createServer } from 'node:http';
import { resolve } from 'node:path';
import { isIP } from 'node:net';
import { fileURLToPath } from 'node:url';
import { HttpError, json, readLogin, serveStatic, setCommonHeaders } from './server/http.mjs';
import { albumFields, mapList, navidromeOrigin, proxyMedia, requestMetadata, songFields } from './server/navidrome.mjs';

const staticRoot = fileURLToPath(new URL('./public/', import.meta.url));
const localProperties = fileURLToPath(new URL('../local.properties', import.meta.url));
const defaultSessionDuration = 8 * 60 * 60 * 1000;
const allowedSorts = new Set(['newest', 'alphabeticalByName', 'random', 'frequent', 'recent']);

function configuredServer() {
  if (process.env.OG_SERVER !== undefined) return process.env.OG_SERVER;
  try {
    const config = readFileSync(localProperties, 'utf8');
    return /^HOME_MUSIC_DEFAULT_SERVER[ \t]*=[ \t]*([^\r\n]*)/m.exec(config)?.[1] ?? '';
  } catch (error) {
    if (error.code !== 'ENOENT') throw new Error('Could not read local.properties.');
    return '';
  }
}

function integerParam(params, name, fallback, min, max) {
  const value = params.get(name);
  if (value === null) return fallback;
  if (!/^\d+$/.test(value) || Number(value) < min || Number(value) > max) {
    throw new HttpError(400, 'Invalid ' + name + '.');
  }
  return Number(value);
}

function requiredParam(params, name, max) {
  const value = params.get(name);
  if (!value?.trim() || value.length > max || /[\u0000-\u001f\u007f]/.test(value)) {
    throw new HttpError(400, 'Invalid ' + name + '.');
  }
  return value;
}

function hostedOrigin(value) {
  if (!value) return null;
  const url = new URL(value);
  if (url.protocol !== 'https:' || url.origin !== value) {
    throw new Error('OG_PUBLIC_ORIGIN must be an exact HTTPS origin, including any non-default port.');
  }
  return url;
}

function readSessionId(req, hosted) {
  const pattern = hosted ? /(?:^|;\s*)__Secure-og_session=([a-f0-9]{64})(?=;|$)/
                         : /(?:^|;\s*)og_session=([a-f0-9]{64})(?=;|$)/;
  return pattern.exec(req.headers.cookie ?? '')?.[1];
}

function cookie(id, maxAge, hosted) {
  const prefix = hosted ? '__Secure-' : '';
  const path = hosted ? '/og-api/; Secure' : '/';
  return prefix + 'og_session=' + id + '; Max-Age=' + maxAge + '; Path=' + path + '; HttpOnly; SameSite=Strict';
}

async function browse(server, account, url, signal) {
  const params = url.searchParams;
  if (url.pathname === '/api/album') {
    const result = await requestMetadata(server, 'getAlbum', account, { id: requiredParam(params, 'id', 1024) }, signal);
    const album = albumFields(result.album);
    if (!album) throw new HttpError(404, 'Album not found.');
    return { album, songs: mapList(result.album.song, songFields) };
  }
  const size = integerParam(params, 'size', 30, 1, 100);
  const offset = integerParam(params, 'offset', 0, 0, 100_000);
  if (url.pathname === '/api/albums') {
    const type = params.get('type') ?? 'newest';
    if (!allowedSorts.has(type)) throw new HttpError(400, 'Invalid sort order.');
    const result = await requestMetadata(server, 'getAlbumList2', account, { type, size, offset }, signal);
    return { albums: mapList(result.albumList2?.album, albumFields) };
  }
  const query = requiredParam(params, 'q', 256).trim();
  const result = await requestMetadata(server, 'search3', account, {
    query, artistCount: 0, albumCount: size, albumOffset: offset, songCount: size, songOffset: offset,
  }, signal);
  return {
    albums: mapList(result.searchResult3?.album, albumFields),
    songs: mapList(result.searchResult3?.song, songFields),
  };
}

const getRoutes = new Set(['/api/session', '/api/albums', '/api/album', '/api/search', '/api/cover', '/api/stream']);
const postRoutes = new Set(['/api/login', '/api/logout']);

export function createWebServer({
  upstream = configuredServer(),
  publicOrigin = process.env.OG_PUBLIC_ORIGIN,
  publicDirectory = staticRoot,
  sessionDuration = defaultSessionDuration,
} = {}) {
  const server = navidromeOrigin(upstream);
  const hosted = hostedOrigin(publicOrigin);
  if (hosted && !server) throw new Error('Hosted mode needs an explicit Navidrome server.');
  const displayOrigin = hosted?.origin ?? (server ? new URL(server).origin : undefined);
  const publicPath = realpathSync(publicDirectory);
  const sessions = new Map();
  let loginAttempts = [];
  const expireSessions = () => {
    const now = Date.now();
    for (const [id, session] of sessions) {
      if (session.expires <= now) sessions.delete(id);
    }
  };

  const httpServer = createServer({ requestTimeout: 15_000, headersTimeout: 10_000 }, async (req, res) => {
    setCommonHeaders(res);
    const abort = new AbortController();
    res.once('close', () => {
      if (!res.writableFinished) abort.abort();
    });
    try {
      const port = req.socket.localPort;
      const portSuffix = port === 80 ? '' : ':' + port;
      const host = req.headers.host?.toLowerCase();
      // The only listener is IPv4 loopback. Caddy preserves Host and replaces
      // X-Forwarded-Proto. Forwarded-Host never determines our allowed origin.
      if (hosted) {
        if (host !== hosted.host || req.headers['x-forwarded-proto'] !== 'https') {
          throw new HttpError(403, 'Use the configured HTTPS address.');
        }
      } else if (host !== '127.0.0.1' + portSuffix && host !== 'localhost' + portSuffix) {
        throw new HttpError(403, 'Open this server using its localhost address.');
      }
      const origin = hosted?.origin ?? 'http://' + host;
      if (!req.url?.startsWith('/') || req.url.startsWith('//') || req.url.includes('\\')) {
        throw new HttpError(400, 'Invalid request URL.');
      }
      const url = new URL(req.url, origin);
      const prefix = hosted ? '/og-api/' : '/api/';
      if (!url.pathname.startsWith(prefix)) {
        await serveStatic(req, res, url.pathname, publicPath);
        return;
      }
      if (hosted) url.pathname = '/api/' + url.pathname.slice(prefix.length);
      const fetchSite = req.headers['sec-fetch-site'];
      if (fetchSite === 'cross-site' || fetchSite === 'same-site' ||
          (req.headers.origin && req.headers.origin !== origin) ||
          (req.method === 'POST' && req.headers.origin !== origin)) {
        throw new HttpError(403, 'Open the web player from the same address.');
      }
      const method = getRoutes.has(url.pathname) ? 'GET' : postRoutes.has(url.pathname) ? 'POST' : null;
      if (!method) throw new HttpError(404, 'API route not found.');
      if (method !== req.method) throw new HttpError(405, 'Method not allowed.', { Allow: method });

      const sessionId = readSessionId(req, hosted);
      let account = sessions.get(sessionId);
      if (account && account.expires <= Date.now()) {
        sessions.delete(sessionId);
        account = undefined;
      }
      if (url.pathname === '/api/session') {
        json(res, {
          authenticated: Boolean(account), configured: Boolean(server), server: displayOrigin, username: account?.username,
        });
      } else if (url.pathname === '/api/logout') {
        sessions.delete(sessionId);
        json(res, { authenticated: false }, 200, { 'Set-Cookie': cookie('', 0, hosted) });
      } else if (url.pathname === '/api/login') {
        if (!server) throw new HttpError(503, 'The Home Music server is not configured.');
        const now = Date.now();
        const forwarded = req.headers['x-forwarded-for'];
        const client = hosted && isIP(forwarded) ? forwarded : 'local';
        loginAttempts = loginAttempts.filter(attempt => attempt.when > now - 60_000);
        if (loginAttempts.length >= 100 || loginAttempts.filter(a => a.client === client).length >= 10) {
          throw new HttpError(429, 'Too many sign-in attempts. Try again in a minute.', { 'Retry-After': '60' });
        }
        loginAttempts.push({ when: now, client });
        const credentials = await readLogin(req);
        await requestMetadata(server, 'ping', credentials, {}, abort.signal);
        expireSessions();
        sessions.delete(sessionId);
        if (sessions.size >= 128) throw new HttpError(503, 'Too many active sessions. Try again later.');
        const id = randomBytes(32).toString('hex');
        sessions.set(id, { ...credentials, expires: Date.now() + sessionDuration });
        json(res, { authenticated: true, username: credentials.username }, 200, {
          'Set-Cookie': cookie(id, Math.ceil(sessionDuration / 1000), hosted),
        });
      } else {
        if (!account) throw new HttpError(401, 'Sign in to your Home Music account.');
        if (url.pathname === '/api/cover') {
          const id = requiredParam(url.searchParams, 'id', 1024);
          const size = integerParam(url.searchParams, 'size', 360, 16, 1024);
          await proxyMedia(server, 'getCoverArt', account, { id, size }, req, res, abort.signal);
        } else if (url.pathname === '/api/stream') {
          const id = requiredParam(url.searchParams, 'id', 1024);
          await proxyMedia(server, 'stream', account, { id, format: 'mp3', maxBitRate: 192 }, req, res, abort.signal);
        } else {
          try {
            json(res, await browse(server, account, url, abort.signal));
          } catch (error) {
            if (error.status === 401) sessions.delete(sessionId);
            throw error;
          }
        }
      }
    } catch (error) {
      if (res.destroyed) return;
      if (res.headersSent) {
        res.destroy();
      } else if (error instanceof HttpError) {
        json(res, { error: error.message }, error.status, error.headers);
      } else {
        json(res, { error: 'The web player could not complete the request.' }, 500);
      }
    }
  });
  const expiry = setInterval(expireSessions, 60_000);
  expiry.unref();
  httpServer.once('close', () => {
    clearInterval(expiry);
    sessions.clear();
  });
  return httpServer;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const port = Number(process.env.PORT ?? 8787);
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    console.error('PORT must be an integer between 1 and 65535.');
    process.exitCode = 1;
  } else {
    try {
      const server = createWebServer();
      server.on('error', error => {
        console.error(error.code === 'EADDRINUSE' ? 'The web player port is already in use.' : 'Could not start the web player.');
        process.exitCode = 1;
      });
      server.listen(port, '127.0.0.1', () => console.log('OpenGroove is ready at http://127.0.0.1:' + port));
    } catch (error) {
      console.error(error.message);
      process.exitCode = 1;
    }
  }
}
