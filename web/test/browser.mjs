// Optional browser suite. Uses FFmpeg and a synthetic loopback fixture.
import { execFileSync } from 'node:child_process'
import { once } from 'node:events'
import { createServer } from 'node:http'
import { createRequire } from 'node:module'
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import assert from 'node:assert/strict'
import { createWebServer } from '../server.mjs'

const { chromium } = createRequire(import.meta.url)('playwright-core')
async function listen(server) {
  server.listen(0, '127.0.0.1')
  await once(server, 'listening')
  return 'http://127.0.0.1:' + server.address().port
}
const audio = await readFile(new URL('../public/audio/0.mp3', import.meta.url))
const picture = await readFile(new URL('../public/art/afterglow.webp', import.meta.url))
const album = {
  id: 'a + &音',
  name: 'Music <2026>',
  artist: '测试',
  coverArt: 'a',
  songCount: 1,
  year: '<img alt="test-injection">',
}
const track = {
  id: 'song/+?&',
  albumId: album.id,
  album: album.name,
  title: 'Track <1>',
  artist: album.artist,
  coverArt: 'a',
  duration: 8,
}
const upstream = createServer((req, res) => {
  const url = new URL(req.url, 'http://localhost')
  const endpoint = url.pathname.split('/').pop().split('.')[0]
  if (endpoint === 'stream' || endpoint === 'getCoverArt') {
    res.writeHead(200, { 'Content-Type': endpoint === 'stream' ? 'audio/mpeg' : 'image/webp' })
    res.end(endpoint === 'stream' ? audio : picture)
    return
  }
  const kids = { id: 'school', owner: 'tester', name: 'Kids' }
  const data = {
    playlists: { playlist: [kids] },
    playlist: { ...kids, entry: [{ ...track, title: 'Morning Star', id: 'kid-1' }, track] },
    status: 'ok',
    albumList2: { album: [album] },
    album: { ...album, song: [track] },
    searchResult3: { song: [track] },
  }
  if (url.searchParams.get('u') !== 'tester') Object.assign(data, { status: 'failed', error: { code: 40 } })
  res.setHeader('Content-Type', 'application/json')
  res.end(JSON.stringify({ 'subsonic-response': data }))
})
const videoDirectory = await mkdtemp(join(tmpdir(), 'og-browser-video-'))
let browser, app
try {
  for (const [file, pattern] of [['demo.mp4', 'testsrc2'], ['alternate.mp4', 'smptebars']]) {
    execFileSync(process.env.FFMPEG_BIN || 'ffmpeg', [
      '-nostdin', '-hide_banner', '-loglevel', 'error', '-f', 'lavfi',
      '-i', pattern + '=size=640x360:rate=24:duration=8', '-an',
      '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-preset', 'ultrafast', '-movflags', '+faststart',
      join(videoDirectory, file),
    ])
  }
  await writeFile(join(videoDirectory, 'videos.json'), JSON.stringify({
    owner: 'tester',
    videos: [{ id: 'kid-1', file: 'demo.mp4', noLyricsFile: 'alternate.mp4' }],
  }))
  app = createWebServer({ upstream: await listen(upstream), videoDirectory })
  const origin = await listen(app)
  browser = await chromium.launch({ executablePath: process.env.CHROME_BIN, args: ['--mute-audio'] })
  const p = await browser.newPage({ viewport: { width: 1280, height: 780 } })
  p.setDefaultTimeout(6000)
  const errors = []
  p.on('pageerror', (e) => errors.push(e.message))
  const click = async (key, scope = '') =>
    p
      .locator(scope + ' [data-do="' + key + '"]')
      .first()
      .click()
  const wait = async (selector) => p.locator(selector).first().waitFor()
  const playing = () => p.waitForFunction(() => document.querySelector('audio').currentTime > 0.1)
  await p.goto(origin)
  await wait('.hero.art0')
  assert.ok(await p.isHidden('#kidsShortcut'))
  await click('playAll')
  await playing()
  await click('play', '#player')
  await click('next', '#player')
  await playing()
  assert.equal(await p.textContent('.identity b'), 'First Light')
  await click('play', '#player')
  await click('like:now')
  await click('likes', '#sidebar')
  assert.equal(await p.textContent('.row b'), 'First Light')
  await click('options:0')
  await click('save')
  await click('saveNew')
  await p.fill('#create input', 'Playlist <X>')
  await p.click('#create button')
  assert.equal(await p.textContent('main h2'), 'Playlist <X>')
  assert.equal(await p.textContent('.row b'), 'First Light')
  await click('options:0')
  await click('insert')
  await click('queue', '#sidebar')
  assert.equal(await p.locator('.row').count(), 4)
  await click('up:1')
  await click('remove:3')
  await click('clear')
  assert.ok(await p.isDisabled('#player [data-do=play]'))
  await p.fill('#search', 'NORESULT')
  await wait('main .empty p')
  await p.waitForFunction(() => document.querySelector('main').innerText.includes('No results'))
  await p.fill('#search', 'Mira')
  await wait('.card')
  await click('album:0')
  await wait('.detail')
  await click('back', 'header')
  await wait('.card')
  await click('language', 'header')
  await click('lang:1')
  assert.equal(await p.getAttribute('html', 'lang'), 'zh-Hans')
  await p.reload()
  await wait('.hero')
  assert.equal(await p.getAttribute('html', 'lang'), 'zh-Hans')
  for (const width of [320, 390, 630, 896, 1440]) {
    await p.setViewportSize({ width, height: 844 })
    assert.ok(
      await p.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth),
      'overflow at ' + width,
    )
  }
  await p.setViewportSize({ width: 390, height: 844 })
  await click('menu', '#mobile')
  await click('language', '#sidebar')
  await click('lang:2')
  assert.equal(await p.getAttribute('html', 'lang'), 'zh-Hant')
  await click('account', 'header')
  await p.fill('[name=username]', 'wrong')
  await p.fill('[name=password]', 'synthetic')
  await p.click('#login button')
  await p.waitForFunction(() => document.querySelector('#error').innerText.includes('登入失敗'))
  await p.fill('[name=username]', 'tester')
  await p.click('#login button')
  await wait('.hero.private')
  assert.equal(await p.textContent('.hero h1'), 'Music <2026>')
  assert.equal(await p.locator('[name=password]').count(), 0)
  assert.equal(await p.locator('[alt=test-injection]').count(), 0)
  await click('playAll')
  await playing()
  assert.equal(await p.textContent('.identity b'), 'Track <1>')
  await wait('[data-do=kids]')
  for (const width of [320, 390, 630, 896, 1440]) {
    await p.setViewportSize({ width, height: 844 })
    assert.ok(await p.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    assert.ok(await p.evaluate(
      () => document.querySelector('[data-do=playKids]').getBoundingClientRect().bottom < innerHeight,
    ))
    if (process.env.OG_SCREEN_DIR && [390, 1440].includes(width)) {
      await p.screenshot({ path: process.env.OG_SCREEN_DIR + '/kids-' + width + '.png' })
    }
  }
  await p.setViewportSize({ width: 390, height: 844 })
  await click('playKids')
  await playing()
  assert.equal(await p.textContent('.identity b'), 'Morning Star')
  await click('kids')
  await wait('.detail')
  assert.equal(await p.textContent('main h1'), 'Kids')
  assert.equal(await p.locator('.row').count(), 2)
  assert.equal(await p.textContent('.row .song b >> nth=0'), 'Morning Star')
  assert.equal(await p.textContent('[data-do="watch:0"]'), '觀看')
  assert.equal(await p.textContent('[data-do="listen:0"]'), '聽歌')
  assert.equal(await p.locator('[data-do="watch:1"]').count(), 0)
  await click('menu', '#mobile')
  await click('language', '#sidebar')
  await click('lang:0')
  await wait('[data-do="watch:0"]')
  for (const width of [320, 390, 630, 896, 1440]) {
    await p.setViewportSize({ width, height: 844 })
    assert.ok(await p.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    const actions = await p.locator('.videoRow .watchActions').boundingBox()
    assert.ok(actions.height >= 44 && actions.x + actions.width <= width)
    if (process.env.OG_SCREEN_DIR && [390, 1440].includes(width)) {
      await p.screenshot({ path: join(process.env.OG_SCREEN_DIR, 'watch-list-' + width + '.png') })
    }
  }
  await p.setViewportSize({ width: 390, height: 844 })
  const videoPlaying = () => p.waitForFunction(() => {
    const video = document.querySelector('#watchVideo')
    return video?.videoWidth > 0 && !video.paused && video.readyState >= 3 &&
      video.getVideoPlaybackQuality().totalVideoFrames > 0 && video.currentTime > 0.15
  })
  const videoReply = (alternate = false) => p.waitForResponse((response) => {
    const url = new URL(response.url())
    return url.pathname === '/api/video' && (url.searchParams.get('lyrics') === 'off') === alternate
  })
  await click('listen:0')
  await p.locator('#audio').evaluate((audio) => { audio.currentTime = 1 })
  await p.waitForFunction(() => {
    const audio = document.querySelector('#audio')
    return !audio.paused && !audio.seeking && audio.readyState >= 3 && audio.currentTime >= 1
  })
  const defaultVideo = videoReply()
  await click('watch:0')
  assert.match((await defaultVideo).headers()['content-type'], /^video\/mp4/)
  await videoPlaying()
  assert.equal(await p.locator('#audio').evaluate((a) => a.paused), true)
  assert.equal(await p.textContent('#watchTitle'), 'Morning Star')
  assert.ok(await p.locator('#watchVideo').evaluate((v) => v.currentTime >= 1))
  if (process.env.OG_SCREEN_DIR) {
    await p.screenshot({ path: join(process.env.OG_SCREEN_DIR, 'watch-player-390.png') })
  }
  await click('toggleWatchFullscreen')
  await p.waitForFunction(() => document.fullscreenElement?.id === 'watchSurface')
  assert.equal(await p.locator('#watchVideo').evaluate((v) => getComputedStyle(v).objectFit), 'contain')
  await p.waitForFunction(() => document.querySelector('#watchDialog').classList.contains('watchQuiet'))
  await p.mouse.move(170, 170)
  await p.waitForFunction(() => !document.querySelector('#watchDialog').classList.contains('watchQuiet'))
  await p.locator('#watchVideo').evaluate((video) => video.pause())
  await click('videoFill')
  assert.equal(await p.locator('#watchVideo').evaluate((v) => getComputedStyle(v).objectFit), 'cover')
  await p.evaluate(() => document.exitFullscreen())
  await p.waitForFunction(() => !document.querySelector('#watchDialog').classList.contains('watchImmersive'))
  assert.equal(await p.getAttribute('[data-do=videoFit]', 'aria-pressed'), 'true')
  assert.ok(await p.isVisible('#watchDialog'))
  assert.equal(await p.locator('#watchVideo').evaluate((v) => getComputedStyle(v).objectFit), 'contain')

  // Emulate a browser that cannot put an arbitrary element in native fullscreen.
  await p.locator('#watchSurface').evaluate((surface) => { surface.requestFullscreen = undefined })
  await click('toggleWatchFullscreen')
  await wait('#watchDialog.watchImmersive')
  assert.equal(await p.evaluate(() => document.fullscreenElement), null)
  for (const [width, height] of [[360, 880], [880, 360], [673, 841], [1440, 900]]) {
    await p.setViewportSize({ width, height })
    await p.waitForFunction(() => {
      const box = document.querySelector('#watchVideo').getBoundingClientRect()
      return box.x === 0 && box.y === 0 && box.width === innerWidth && box.height === innerHeight
    })
    const tools = await p.locator('.watchTools').boundingBox()
    assert.ok(tools.x >= 0 && tools.x + tools.width <= width)
    assert.ok(await p.isVisible('[data-do=listenVideo]'))
    if (process.env.OG_SCREEN_DIR && width === 880) {
      await p.screenshot({ path: join(process.env.OG_SCREEN_DIR, 'watch-fullscreen-landscape.png') })
    }
  }
  await click('videoFill')
  await click('toggleWatchFullscreen')
  assert.ok(await p.isVisible('#watchDialog'))
  assert.equal(await p.getAttribute('[data-do=videoFit]', 'aria-pressed'), 'true')
  await click('toggleWatchFullscreen')
  await wait('#watchDialog.watchImmersive')
  await p.keyboard.press('Escape')
  await p.waitForFunction(() => !document.querySelector('#watchDialog').classList.contains('watchImmersive'))
  assert.ok(await p.isVisible('#watchDialog'))
  await p.locator('#watchSurface').evaluate((surface) => { delete surface.requestFullscreen })
  await p.setViewportSize({ width: 390, height: 844 })
  await p.locator('#watchVideo').evaluate((video) => {
    video.currentTime = 3
    return video.play()
  })
  await p.waitForFunction(() => {
    const video = document.querySelector('#watchVideo')
    return !video.seeking && video.currentTime >= 3
  })
  const alternateVideo = videoReply(true)
  await click('toggleLyrics')
  assert.ok((await alternateVideo).ok())
  await videoPlaying()
  assert.equal(await p.getAttribute('[data-do=toggleLyrics]', 'aria-pressed'), 'false')
  assert.ok(await p.locator('#watchVideo').evaluate((v) => v.currentTime >= 3))
  await click('toggleWatchFullscreen')
  await p.waitForFunction(() => document.fullscreenElement?.id === 'watchSurface')
  await click('listenVideo')
  await p.waitForFunction(() => !document.fullscreenElement)
  assert.ok(await p.isHidden('#watchDialog'))
  assert.equal(await p.locator('#watchVideo').count(), 0)
  await p.waitForFunction(() => {
    const audio = document.querySelector('#audio')
    return !audio.paused && !audio.seeking && audio.readyState >= 3 && audio.currentTime >= 3
  })
  assert.equal(await p.textContent('.identity b'), 'Morning Star')
  await p.route('**/api/video?*', (route) => route.fulfill({ status: 503 }), { times: 1 })
  await click('watch:0')
  await wait('[data-do=retryVideo]')
  assert.match(await p.textContent('#watchStatus'), /Could not play/)
  await click('retryVideo')
  await videoPlaying()
  await p.keyboard.press('Escape')
  assert.ok(await p.isHidden('#watchDialog'))
  assert.equal(await p.locator('#audio').evaluate((a) => a.paused), true)
  await click('listen:0')
  await playing()
  assert.equal(await p.textContent('.identity b'), 'Morning Star')
  await click('song:1')
  await playing()
  assert.equal(await p.textContent('.identity b'), 'Track <1>')
  await click('back', 'header')
  await wait('[data-do=kids]')
  await click('account', 'header')
  await click('logout')
  await wait('.hero.art0')
  assert.equal(
    await p
      .locator('body')
      .innerText()
      .then((s) => s.includes('Track <1>')),
    false,
  )
  assert.ok(await p.isHidden('#kidsShortcut'))
  assert.equal((await p.request.get(origin + '/api/video?id=kid-1')).status(), 401)
  assert.deepEqual(errors, [])
  console.log(
    'Browser checks passed for preview, audio, video, Watch/Listen, actual and fallback fullscreen, Fit/Fill, lyrics variants, seeking, retry, playlists, locales, responsive layout and sign-out.',
  )
} finally {
  await browser?.close()
  for (const server of [app, upstream]) {
    server?.close()
    server?.closeAllConnections()
  }
  await rm(videoDirectory, { recursive: true, force: true })
}
