import { createHash, randomBytes } from 'node:crypto';
import http from 'node:http';
import { isIPv4 } from 'node:net';
import https from 'node:https';
import { pipeline } from 'node:stream/promises';
import { HttpError, readBody, singleRange } from './http.mjs';

export function navidromeOrigin(value) {
  if (!value?.trim()) return null;
  const invalid = () => new Error('OG_SERVER must be an HTTPS Navidrome URL without credentials, query or fragment.');
  let url;
  try {
    url = new URL(value.trim());
  } catch {
    throw invalid();
  }
  if (url.username || url.password || url.search || url.hash ||
      (url.protocol !== 'https:' && !(url.protocol === 'http:' && url.hostname === '127.0.0.1'))) {
    throw invalid();
  }
  return url.origin + url.pathname.replace(/\/+$/, '');
}

// OpenSubsonic specifies a salted MD5 token for compatibility with the existing Navidrome account.
function endpointUrl(server, endpoint, account, parameters) {
  const salt = account.salt ?? randomBytes(16).toString('hex');
  const token = account.token ?? createHash('md5').update(account.password + salt, 'utf8').digest('hex');
  const url = new URL(server + '/rest/' + endpoint + '.view');
  url.search = new URLSearchParams({
    u: account.username, t: token, s: salt, v: '1.16.1', c: 'OpenGrooveWeb', f: 'json', ...parameters,
  });
  return url;
}

function unavailable() {
  return new HttpError(502, 'Could not reach the Home Music server.');
}

// On a co-located server, reach the local TLS listener without router hairpin
// NAT. Only the network destination changes. SNI and certificate checks still
// use OG_SERVER's hostname, and no request header can select the address.
const upstreamIP = process.env.OG_UPSTREAM_IPV4;
if (upstreamIP && !isIPv4(upstreamIP)) throw new Error('Invalid OG_UPSTREAM_IPV4.');
function localLookup(_host, options, callback) {
  if (options.all) callback(null, [{ address: upstreamIP, family: 4 }]);
  else callback(null, upstreamIP, 4);
}

function upstream(url, { signal, range, timeout }) {
  return new Promise((resolve, reject) => {
    const client = url.protocol === 'https:' ? https : http;
    const req = client.get(url, {
      ...(upstreamIP && client === https ? { lookup: localLookup } : {}),
      signal,
      headers: { 'Accept-Encoding': 'identity', ...(range ? { Range: range } : {}) },
    }, res => {
      clearTimeout(deadline);
      resolve(res);
    });

    const deadline = setTimeout(() => req.destroy(), timeout);
    req.setTimeout(timeout, () => req.destroy());
    req.on('close', () => clearTimeout(deadline));
    req.on('error', error => {
      const failure = unavailable();
      failure.retryable = error.code === 'ECONNRESET';
      reject(failure);
    });
  });
}

export async function requestMetadata(server, endpoint, account, parameters, signal) {
  const timeout = AbortSignal.any([signal, AbortSignal.timeout(12_000)]);
  // A proxy can reset a connection before response headers arrive. Retry one
  // metadata GET with a new salt inside the original deadline. Never retry an
  // authentication rejection, redirect, partial response or media stream.
  const get = () => upstream(endpointUrl(server, endpoint, account, parameters), {
    signal: timeout, timeout: 12_000,
  });
  const response = await get().catch(error => {
    if (!error.retryable || timeout.aborted) throw error;
    return get();
  });
  if ([401, 403].includes(response.statusCode)) {
    response.destroy();
    throw new HttpError(401, 'Navidrome rejected the login. Check your username and password.');
  }
  if (response.statusCode !== 200) {
    response.destroy();
    throw unavailable();
  }

  let result;
  try {
    result = JSON.parse(await readBody(response, 8 * 1024 * 1024))?.['subsonic-response'];
  } catch {
    response.destroy();
    throw unavailable();
  }
  if (result?.status === 'ok') return result;
  const code = Number(result?.error?.code);
  if (code === 40 || code === 41) {
    throw new HttpError(401, 'Navidrome rejected the login. Check your username and password.');
  }
  if (code === 50) throw new HttpError(403, 'Your account cannot access this item.');
  if (code === 70) throw new HttpError(404, 'This item is no longer available.');
  throw unavailable();
}

const supportedImages = new Set([
  'image/jpeg', 'image/png', 'image/gif', 'image/webp', 'image/avif', 'image/bmp',
]);

export async function proxyMedia(server, endpoint, account, parameters, req, res, signal) {
  const range = endpoint === 'stream' ? req.headers.range : undefined;
  singleRange(range);
  const response = await upstream(endpointUrl(server, endpoint, account, parameters), {
    signal, range, timeout: 30_000,
  });
  const { statusCode, headers } = response;
  if (statusCode === 416) {
    response.destroy();
    const length = /^bytes \*\/\d+$/.test(headers['content-range'])
      ? { 'Content-Range': headers['content-range'] } : {};
    throw new HttpError(416, 'Invalid byte range.', length);
  }
  if (statusCode === 404) {
    response.destroy();
    throw new HttpError(404, 'This item is no longer available.');
  }
  const contentType = headers['content-type']?.split(';')[0]?.trim().toLowerCase() ?? '';
  const contentRange = headers['content-range'] ?? '';
  const isCover = endpoint === 'getCoverArt';
  const isAudio = /^audio\/[-+.\w]+$/.test(contentType) || contentType === 'application/octet-stream';
  if ((statusCode !== 200 && statusCode !== 206) ||
      (statusCode === 206 && !/^bytes \d+-\d+\/(\d+|\*)$/.test(contentRange)) ||
      (headers['content-encoding'] && headers['content-encoding'] !== 'identity') ||
      (isCover ? !supportedImages.has(contentType) : !isAudio)) {
    response.destroy();
    throw new HttpError(isCover ? 404 : 502, isCover ? 'Cover unavailable.' : 'Could not open the audio stream.');
  }

  const outbound = {
    'Content-Type': contentType === 'application/octet-stream' ? 'audio/mpeg' : contentType,
  };
  if (/^\d+$/.test(headers['content-length'])) outbound['Content-Length'] = headers['content-length'];
  if (statusCode === 206) outbound['Content-Range'] = contentRange;
  if (headers['accept-ranges'] === 'bytes' || statusCode === 206) outbound['Accept-Ranges'] = 'bytes';
  res.writeHead(statusCode, outbound);
  await pipeline(response, res, { signal });
}

function allowedFields(value, fields) {
  if (typeof value?.id !== 'string' || !value.id) return null;
  const result = {};
  for (const field of fields) {
    if (typeof value[field] === 'string' || Number.isFinite(value[field])) result[field] = value[field];
  }
  return result;
}

export const albumFields = album => allowedFields(album, [
  'id', 'name', 'artist', 'coverArt', 'songCount', 'year', 'duration', 'artistId',
]);

export function songFields(song) {
  if (song?.isDir || song?.isVideo || /^video$/i.test(song?.type) || /^video\//i.test(song?.contentType)) return null;
  return allowedFields(song, [
    'id', 'title', 'artist', 'album', 'albumId', 'coverArt', 'duration', 'track', 'discNumber', 'year',
  ]);
}

export function mapList(items, map) {
  return Array.isArray(items) ? items.map(map).filter(Boolean) : [];
}
