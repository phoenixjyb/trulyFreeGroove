import { lstatSync, readFileSync, realpathSync } from 'node:fs';
import { isAbsolute, relative, resolve, sep } from 'node:path';
import { HttpError, serveFile } from './http.mjs';

// Only the administrator's private manifest can name files. Neither public assets
// nor user-supplied paths, titles or playlist positions are video identifiers.
export function videoLibrary(directory, publicPath) {
  const entries = new Map();
  let owner;
  if (directory) {
    const root = realpathSync(directory);
    const rel = relative(publicPath, root);
    if (!isAbsolute(rel) && rel !== '..' && !rel.startsWith('..' + sep)) {
      throw new Error('Store Kids videos outside the public directory.');
    }
    const invalid = () => { throw new Error('Invalid private Kids video manifest.'); };
    const path = resolve(root, 'videos.json');
    if (!lstatSync(path).isFile()) invalid();
    let config;
    try {
      config = JSON.parse(readFileSync(path, 'utf8').replace(/^\uFEFF/, ''));
    } catch {
      invalid();
    }
    if (typeof config?.owner !== 'string' || !config.owner.trim() || !Array.isArray(config.videos)) invalid();
    owner = config.owner.toLowerCase();
    const videoFile = name => {
      if (typeof name !== 'string' || !/^[a-z0-9_-][a-z0-9._-]*\.mp4$/i.test(name)) invalid();
      return resolve(root, name);
    };
    for (const item of config.videos) {
      if (typeof item?.id !== 'string' || !item.id.trim() || entries.has(item.id)) invalid();
      entries.set(item.id, {
        file: videoFile(item.file),
        noLyricsFile: item.noLyricsFile == null ? undefined : videoFile(item.noLyricsFile),
      });
    }
  }

  return {
    enabled: entries.size > 0,
    // Grant access only to tracks actually returned by the authenticated Kids lookup.
    grant(account, playlist) {
      account.videoIds = new Set();
      if (account.username.toLowerCase() !== owner) return;
      for (const song of playlist.songs ?? []) {
        const entry = entries.get(song.id);
        if (!entry) continue;
        song.hasVideo = true;
        if (entry.noLyricsFile) song.hasNoLyricsVideo = true;
        account.videoIds.add(song.id);
      }
    },
    async stream(req, res, ids, id, noLyrics) {
      const item = ids?.has(id) && entries.get(id);
      const file = noLyrics ? item?.noLyricsFile : item?.file;
      if (!file) throw new HttpError(404, 'Video unavailable.');
      await serveFile(req, res, file, 'video/mp4');
    },
  };
}

// Native clients already have an OpenSubsonic login. Forward their salted
// token solely to Navidrome to read Kids, never into the stream URL or logs.
export function nativeAccount(header) {
  const params = new URLSearchParams(header);
  const username = params.get('u');
  const salt = params.get('s');
  const token = params.get('t');
  if (params.size !== 3 || !username?.trim() || username.length > 256 ||
      !/^[a-f0-9]{32}$/.test(salt) || !/^[a-f0-9]{32}$/.test(token)) {
    throw new HttpError(401, 'Sign in to Home Music.');
  }
  return { username, salt, token };
}
