import { createReadStream } from 'node:fs';
import { realpath, lstat } from 'node:fs/promises';
import { extname, resolve, sep } from 'node:path';
import { pipeline } from 'node:stream/promises';

export class HttpError extends Error {
  constructor(status, message, headers = {}) {
    super(message);
    this.status = status;
    this.headers = headers;
  }
}

export function json(res, body, status = 200, headers = {}) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', ...headers });
  res.end(JSON.stringify(body));
}

export function setCommonHeaders(res) {
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('Content-Security-Policy', [
    "default-src 'self'", "script-src 'self'", "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data: blob:", "media-src 'self' blob:", "connect-src 'self'",
    "object-src 'none'", "frame-ancestors 'none'", "base-uri 'none'", "form-action 'self'",
  ].join('; '));
  res.setHeader('Cross-Origin-Resource-Policy', 'same-origin');
  res.setHeader('Referrer-Policy', 'no-referrer');
  res.setHeader('X-Content-Type-Options', 'nosniff');
}

export async function readBody(stream, maxBytes) {
  // Keep ownership of the stream so a caller can still send a useful error on overflow.
  const chunks = [];
  let bytes = 0;
  for await (const chunk of stream.iterator({ destroyOnReturn: false })) {
    bytes += chunk.length;
    if (bytes > maxBytes) {
      throw new HttpError(413, 'Request is too large.', { Connection: 'close' });
    }
    chunks.push(chunk);
  }
  return Buffer.concat(chunks).toString('utf8');
}

export async function readLogin(req) {
  if (req.headers['content-type']?.split(';')[0]?.trim().toLowerCase() !== 'application/json') {
    throw new HttpError(415, 'Send JSON to sign in.');
  }
  const body = await readBody(req, 8192);
  let data;
  try {
    data = JSON.parse(body);
  } catch {
    throw new HttpError(400, 'Invalid sign-in request.');
  }
  if (typeof data?.username !== 'string' || typeof data?.password !== 'string' ||
      !data.username.trim() || data.username.length > 256 || !data.password || data.password.length > 1024) {
    throw new HttpError(400, 'Enter your Navidrome username and password.');
  }
  return { username: data.username.trim(), password: data.password };
}

const types = new Map([
  ['.html', 'text/html; charset=utf-8'], ['.css', 'text/css; charset=utf-8'],
  ['.js', 'text/javascript; charset=utf-8'], ['.mjs', 'text/javascript; charset=utf-8'],
  ['.json', 'application/json; charset=utf-8'], ['.webmanifest', 'application/manifest+json'],
  ['.svg', 'image/svg+xml'], ['.png', 'image/png'], ['.ico', 'image/x-icon'],
  ['.jpg', 'image/jpeg'], ['.jpeg', 'image/jpeg'], ['.webp', 'image/webp'], ['.avif', 'image/avif'],
  ['.woff2', 'font/woff2'], ['.wav', 'audio/wav'], ['.mp3', 'audio/mpeg'],
  ['.ogg', 'audio/ogg'], ['.m4a', 'audio/mp4'], ['.flac', 'audio/flac'],
]);

// A single byte range is enough for HTML audio and avoids multipart parsing.
export function singleRange(range) {
  if (range == null) return null;
  const match = /^bytes=(\d{0,16})-(\d{0,16})$/.exec(range);
  if (!match || (!match[1] && !match[2])) throw new HttpError(416, 'Invalid byte range.');
  const start = match[1] ? Number(match[1]) : null;
  const end = match[2] ? Number(match[2]) : null;
  if ((start !== null && !Number.isSafeInteger(start)) ||
      (end !== null && !Number.isSafeInteger(end)) ||
      (start !== null && end !== null && end < start) ||
      (start === null && end === 0)) {
    throw new HttpError(416, 'Invalid byte range.');
  }
  return { start, end };
}

export async function serveStatic(req, res, pathname, root) {
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    throw new HttpError(405, 'Method not allowed.', { Allow: 'GET, HEAD' });
  }
  let relative;
  try {
    relative = pathname === '/' ? 'index.html' : decodeURIComponent(pathname.slice(1));
  } catch {
    throw new HttpError(404, 'Page not found.');
  }
  if (relative.split('/').some(segment => !segment || segment.startsWith('.')) || /[\\\0]/.test(relative)) {
    throw new HttpError(404, 'Page not found.');
  }
  const type = types.get(extname(relative));
  if (!type) throw new HttpError(404, 'Page not found.');
  let file;
  try {
    file = await realpath(resolve(root, relative));
    if (!file.startsWith(root + sep)) throw new Error();
  } catch {
    throw new HttpError(404, 'Page not found.');
  }
  await serveFile(req, res, file, type);
}

export async function serveFile(req, res, file, type) {
  const info = await lstat(file).catch(() => null);
  if (!info?.isFile()) throw new HttpError(404, 'Page not found.');

  const headers = { 'Content-Type': type, 'Content-Length': info.size, 'Accept-Ranges': 'bytes' };
  const range = singleRange(req.headers.range);
  let start = 0;
  let end = info.size - 1;
  if (range) {
    start = range.start ?? Math.max(0, info.size - range.end);
    if (range.start !== null && range.end !== null) end = Math.min(end, range.end);
    if (start > end) throw new HttpError(416, 'Invalid byte range.', { 'Content-Range': 'bytes */' + info.size });
    headers['Content-Range'] = 'bytes ' + start + '-' + end + '/' + info.size;
    headers['Content-Length'] = end - start + 1;
  }
  res.writeHead(range ? 206 : 200, headers);
  if (req.method === 'HEAD' || info.size === 0) {
    res.end();
    return;
  }
  await pipeline(createReadStream(file, { start, end }), res);
}
