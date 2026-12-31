// Optional end-to-end suite. Uses an isolated, unauthenticated loopback fixture.
import { once } from 'node:events'
import { createServer } from 'node:http'
import { createRequire } from 'node:module'
import { readFile } from 'node:fs/promises'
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
  const data = {
    status: 'ok',
    albumList2: { album: [album] },
    album: { ...album, song: [track] },
    searchResult3: { song: [track] },
  }
  if (url.searchParams.get('u') !== 'tester') Object.assign(data, { status: 'failed', error: { code: 40 } })
  res.setHeader('Content-Type', 'application/json')
  res.end(JSON.stringify({ 'subsonic-response': data }))
})
const app = createWebServer({ upstream: await listen(upstream) })
const origin = await listen(app)
let browser
try {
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
  assert.deepEqual(errors, [])
  console.log(
    'Browser checks passed for preview, playback, queue, playlists, search, three locales, five sizes, account switching and streaming.',
  )
} finally {
  await browser?.close()
  for (const server of [app, upstream]) {
    server.close()
    server.closeAllConnections()
  }
}
