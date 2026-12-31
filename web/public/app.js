import { icon } from './icons.js'
import { Queue, preview, samples, time } from './library.js'
import { t, languages, setLanguage } from './labels.js'

// Navidrome's native UI owns /api on the shared HTTPS origin.
const hosted = location.protocol === 'https:'
const apiRoot = hosted ? '/og-api/' : '/api/'
const $ = (selector) => document.querySelector(selector)
const audio = $('#audio'),
  modal = $('#modal'),
  watchDialog = $('#watchDialog'),
  content = $('#content')
const queue = new Queue()
const pageSize = 24
let kidsTracks = []
let kidsRequest = 0
let watching = null
let session = {},
  likes = [],
  recent = [],
  playlists = []
let pages = [],
  cursor = -1,
  view,
  albums = [],
  songs = [],
  heroIndex = 0,
  more = false
let requestId = 0,
  generation = 0,
  toastId,
  searchId,
  selected,
  sort = 'newest'
let loaded = false,
  status = '',
  pending = false,
  lastVolume = 0.8
audio.volume = lastVolume
try {
  setLanguage(Number(localStorage.getItem('ogLanguage')))
} catch {
  setLanguage(0)
}
const esc = (val) =>
  String(val ?? '').replace(
    /[&<>"']/g,
    (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c],
  )
const live = () => session.authenticated
const liked = (song) => likes.some((s) => s.id === song?.id)
function button(action, symbol, label, cls = '', extra = '', size = 20) {
  return `<button type="button" class="icon ${cls}" data-do="${action}" title="${esc(t(label))}" aria-label="${esc(t(label))}" ${extra}>${icon(symbol, size, symbol === 'heart' && cls.includes('active'))}</button>`
}
function primary(action, text, symbol = 'play') {
  return `<button class="primary" data-do="${action}">${icon(symbol, 18)}${t(text)}</button>`
}
function likeButton(song, key) {
  return button('like:' + key, 'heart', liked(song) ? 'Unlike' : 'Like', liked(song) ? 'active' : '')
}
function cover(item, extra = '') {
  let style = '',
    inner = icon('album', 30)
  if (item && !live()) {
    const i = Number(item.coverArt) - 1
    style =
      i === -1
        ? 'background-image:url(/art/afterglow.webp);background-position:81% center'
        : `background-image:url(/art/albums.webp);background-size:300%;background-position:${(i % 3) * 50}% ${Math.floor(i / 3) * 50}%`
    inner = ''
  } else if (item?.coverArt) {
    const url = apiRoot + 'cover?' + new URLSearchParams({ id: item.coverArt, size: 480 })
    inner += `<img alt="" loading="lazy" src="${esc(url)}">`
  }
  return `<span class="cover ${extra}" style="${style}">${inner}</span>`
}
document.addEventListener(
  'error',
  (e) => {
    if (e.target instanceof HTMLImageElement) e.target.remove()
  },
  true,
)
function toast(key) {
  clearTimeout(toastId)
  $('#toast').textContent = t(key)
  $('#toast').hidden = false
  toastId = setTimeout(() => ($('#toast').hidden = true), 3300)
}
async function api(endpoint, params = {}, post) {
  const res = await fetch(
    apiRoot + endpoint + '?' + new URLSearchParams(params),
    post
      ? {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(post),
        }
      : {},
  )
  if (!res.ok) throw Object.assign(new Error('Request failed'), { status: res.status })
  return res.json()
}
const library = async (name, params) => (live() ? api(name, params) : preview(name, params))
function errorText(e) {
  return t(
    e.status === 401
      ? 'Login failed. Check your username and password.'
      : e.status === 429
        ? 'Too many attempts. Try again later.'
        : 'Could not reach the library. Check the server and try again.',
  )
}
function handleFailure(e) {
  if (e.status === 401 && live()) {
    resetLibrary({ ...session, authenticated: false, username: null })
    accountDialog()
    $('#error').textContent = t('Session expired. Sign in again.')
    return
  }
  toast(errorText(e))
}
function resetLibrary(next) {
  generation++
  kidsTracks = []
  closeVideo()
  view = null
  content.replaceChildren()
  requestId++
  albums = []
  songs = []
  modal.replaceChildren()
  session = next
  modal.close()
  selected = null
  likes = []
  recent = []
  playlists = live()
    ? []
    : [
        { name: 'Late Night', songs: [samples[6], samples[0], samples[11]] },
        { name: 'Slow Mornings', songs: [samples[8], samples[4], samples[7]] },
      ]
  queue.shuffle = false
  queue.repeat = 0
  queue.replace(live() ? [] : samples)
  loadCurrent(false)
  pages = []
  cursor = -1
  heroIndex = 0
  sort = 'newest'
  shell()
  navigate('home')
}
const routes = {
  home: ['home', 'Home'],
  albums: ['album', 'Albums'],
  likes: ['heart', 'Liked songs'],
  recent: ['history', 'Recently played'],
  queue: ['queue', 'Queue'],
  menu: ['menu', 'Menu'],
}
function navItem(key) {
  const [symbol, label] = routes[key]
  return `<button data-do="${key}" class="navitem">${icon(symbol, 21)}<span>${t(label)}</span></button>`
}
function brand() {
  return '<button class="brand" data-do="home"><img alt="" src="/logo.svg">OpenGroove</button>'
}
function sidebar() {
  $('#sidebar').innerHTML = `${brand()}
    <div class="navblock"><small>${t('Browse')}</small>${navItem('home')}${navItem('albums')}</div>
    <div class="navblock"><small>${t('Library')}</small>${navItem('likes')}${navItem('recent')}${navItem('queue')}</div>
    <div class="navblock playlists">
      <small>${t('Playlists')}${button('create', 'add', 'New playlist')}</small>
      ${playlists.map((p, i) => `<button data-do="playlist:${i}" class="navitem">${cover(p.songs[0])}<span>${esc(p.name)}</span></button>`).join('')}
      ${playlists.length ? '' : `<button data-do="create" class="navitem">${icon('add')}${t('New playlist')}</button>`}
    </div>
    <div class="sidebottom"><div class="mobileLanguage">${option('language', 'globe', t('Language'))}</div><button class="account" data-do="account">
      <i class="${live() ? 'online' : ''}"></i><span><b>${t(live() ? 'Home Music' : 'Preview library')}</b>
      <em>${live() ? esc(session.username) : 'OpenGroove'}</em></span>${icon('right', 17)}</button></div>`
  navStatus()
}
function navStatus() {
  const key =
    view?.kind === 'playlist' ? 'playlist:' + view.id : view?.kind === 'album' ? 'albums' : view?.kind
  document.querySelectorAll('.navitem').forEach((el) => {
    if (el.dataset.do === key) el.setAttribute('aria-current', 'page')
    else el.removeAttribute('aria-current')
  })
}
function shell() {
  $('#mobile').innerHTML = ['home', 'albums', 'likes', 'queue', 'menu'].map(navItem).join('')
  sidebar()
  $('header').innerHTML =
    `<div class="arrows">${button('back', 'left', 'Back')}${button('forward', 'right', 'Forward')}</div>
    <label class="search">${icon('search', 20)}
      <input id="search" type="search" maxlength="256" placeholder="${t('Search songs, artists, albums')}" aria-label="${t('Search')}" autocomplete="off">
      <kbd>/</kbd></label>
    <div class="rightTools">${button('language', 'globe', 'Language')}
      <button class="connect" data-do="account">${icon(live() ? 'user' : 'server', 17)}<span>${live() ? esc(session.username) : t('Connect')}</span></button></div>`
  $('#search').addEventListener('input', search)
  player()
}
function search() {
  clearTimeout(searchId)
  const q = $('#search').value.trim()
  if (q === '') return navigate('home', '', view.kind === 'search')
  searchId = setTimeout(() => navigate('search', q, view.kind === 'search'), 220)
}
function navigate(kind, id = '', replace = false) {
  if (!replace) pages.splice(++cursor)
  pages[cursor] = { kind, id }
  showPage()
}
// Keep the shortcut independent of the featured album and the first catalog page.
async function showKidsShortcut() {
  const ticket = ++kidsRequest
  const slot = $('#kidsShortcut')
  slot.hidden = true
  slot.replaceChildren()
  if (!live() || view.kind !== 'home') return
  try {
    const result = await api('kids')
    if (ticket !== kidsRequest) return
    kidsTracks = result.available ? result.songs : []
    if (!result.available) return
    slot.innerHTML = `<button class="kidsOpen" data-do="kids">
      <img src="/art/kids.webp" alt="">
      <span><b>Kids</b><em>${t('Playlist')} · ${kidsCount()}</em></span>
    </button>${kidsTracks.length ? `<button class="kidsPlay" data-do="playKids" aria-label="${t('Play Kids')}">${icon('play', 23)}<span>${t('Play')}</span></button>` : ''}`
  } catch (e) {
    if (ticket !== kidsRequest) return
    if (e.status === 401) return handleFailure(e)
    // A temporary playlist lookup failure should not block the rest of Home.
    slot.innerHTML = `<button class="kidsOpen" data-do="retryKids"><img src="/art/kids.webp" alt=""><span><b>Kids</b><em>${t('Try again')}</em></span></button>`
  }
  slot.hidden = false
}
function kidsCount() {
  return kidsTracks.length + ' ' + t(kidsTracks.length === 1 ? 'track' : 'tracks')
}

function showPage() {
  clearTimeout(searchId)
  modal.close()
  closeVideo()
  document.body.classList.remove('menu')
  view = pages[cursor]
  showKidsShortcut()
  $('#search').value = view.kind === 'search' ? view.id : ''
  $('[data-do=back]').disabled = cursor <= 0
  $('[data-do=forward]').disabled = cursor === pages.length - 1
  navStatus()
  $('.sound [data-do=queue]').classList.toggle('active', view.kind === 'queue')
  window.scrollTo(0, 0)
  loadPage()
}
function empty(message, symbol = 'album', retry = false) {
  return `<div class="empty">${icon(symbol, 36)}<p>${esc(t(message))}</p>${retry ? primary('retry', 'Try again', 'repeat') : ''}</div>`
}
async function loadPage(append = false) {
  const ticket = ++requestId
  const { kind, id } = view
  const offset = append ? Math.max(albums.length, songs?.length || 0) : 0
  if (!append) {
    albums = []
    songs = []
    more = false
    content.innerHTML = empty('Loading…', 'wave')
  }
  try {
    if (['home', 'albums', 'album', 'search'].includes(kind)) {
      const apiName = kind === 'home' ? 'albums' : kind
      const result = await library(apiName, {
        ...(kind === 'search'
          ? { q: id }
          : kind === 'album'
            ? { id }
            : { type: kind === 'home' ? 'newest' : sort }),
        offset,
        size: pageSize,
      })
      if (ticket !== requestId) return
      const chunk = result.album ? [result.album] : result.albums || []
      albums.push(...chunk)
      songs.push(...(result.songs || []))
      more = Math.max(chunk.length, result.songs?.length || 0) >= pageSize
      if (kind === 'home' && albums.length) {
        heroIndex %= Math.min(3, albums.length)
        const details = await library('album', { id: albums[heroIndex].id }).catch((error) => {
          // One unavailable record must not hide the rest of the collection.
          if (error.status === 401) throw error
          return null
        })
        if (ticket !== requestId) return
        songs = details?.songs ?? null
      }
    }
    render()
  } catch (e) {
    if (ticket !== requestId) return
    if (e.status === 401) return handleFailure(e)
    content.innerHTML = empty(errorText(e), 'server', true)
  }
}

function cards(items, strip = false) {
  return `<div class="cards ${strip ? 'strip' : ''}">${items
    .map(
      (a) => `
    <article class="card">
      <button class="album" data-do="album:${albums.indexOf(a)}">${cover(a)}<b>${esc(a.name)}</b><em>${esc(a.artist || t('Unknown artist'))}</em></button>
      ${button('albumPlay:' + albums.indexOf(a), 'play', 'Play album', 'cardPlay')}
    </article>`,
    )
    .join('')}</div>`
}
function heading(text, action = '') {
  return `<div class="heading"><h2>${esc(t(text))}</h2>${action}</div>`
}
function watchActions(song, index) {
  return `<div class="watchActions">
    <button type="button" class="watchAction" data-do="watch:${index}" aria-label="${esc(t('Watch') + ' — ' + song.title)}">${icon('video', 18)}${t('Watch')}</button>
    <button type="button" class="listenAction" data-do="listen:${index}" aria-label="${esc(t('Listen') + ' — ' + song.title)}">${icon('songs', 17)}${t('Listen')}</button>
  </div>`
}
function trackTable(list, inQueue = false) {
  const hasVideos = view.kind === 'kids' && list.some((song) => song.hasVideo === true)
  return `<div class="tracks${hasVideos ? ' tracksWithVideo' : ''}">${list
    .map(
      (s, i) => `
    <div class="row${view.kind === 'kids' && s.hasVideo === true ? ' videoRow' : ''}" data-index="${i}">
      <button class="song" data-do="song:${i}">
        <span class="number">${i + 1}</span>${cover(s)}
        <span class="details"><b>${esc(s.title)}</b><em>${esc(s.artist)}</em></span>
      </button>
      <button class="albumlink" data-do="trackAlbum:${i}" ${s.albumId ? '' : 'disabled'}>${esc(s.album)}</button>
      <span class="duration">${time(s.duration)}</span>
      ${hasVideos ? (s.hasVideo === true ? watchActions(s, i) : '<div class="watchActions"></div>') : ''}
      ${
        inQueue
          ? `<div class="reorder">${button('up:' + i, 'up', 'Move up', '', i ? '' : 'disabled', 16)}
        ${button('down:' + i, 'down', 'Move down', '', i < list.length - 1 ? '' : 'disabled', 16)}
        ${button('remove:' + i, 'close', 'Remove', '', '', 17)}</div>`
          : `${likeButton(s, i)}${button('options:' + i, 'more', 'More options')}`
      }
    </div>`,
    )
    .join('')}</div>`
}
function hero() {
  const a = albums[heroIndex]
  const count = songs?.length ?? (Number(a.songCount) || 0)
  const dots = albums
    .slice(0, 3)
    .map(
      (item, i) =>
        `<button data-do="hero:${i}" aria-label="${esc(item.name)}" aria-pressed="${heroIndex === i}"></button>`,
    )
    .join('')
  return `<section class="hero ${live() ? 'private' : 'art' + heroIndex}">
    ${live() && a.coverArt ? cover(a, 'atmosphere') : ''}
    ${live() || heroIndex ? cover(a, 'featureArt') : ''}
    <div class="heroCopy"><small>${icon('wave', 19)} ${t('Featured album')}${live() ? '' : '<span class="previewMark">' + t('Preview') + '</span>'}</small>
      <h1><button data-do="album:${heroIndex}">${esc(a.name)}</button></h1>
      <p>${[esc(a.artist), esc(a.year), count + ' ' + t(count === 1 ? 'track' : 'tracks')].filter(Boolean).join(' <span>·</span> ')}</p>
      <div class="actions">${!songs ? primary('retry', 'Try again', 'repeat') : count ? primary('playAll', 'Play album') + button('addAlbum', 'listadd', 'Add to queue', 'circle') : t('No tracks in this album')}</div>
    </div>
    ${albums.length > 1 ? `<div class="dots">${dots}</div>` : ''}
  </section>`
}
function render() {
  const { kind, id } = view
  const moreButton = more ? `<button class="secondary load" data-do="more">${t('Load more')}</button>` : ''
  let html = ''
  if (kind === 'home') {
    if (albums.length) {
      const others = albums.filter((_, i) => i !== heroIndex)
      html = hero()
      if (others.length)
        html +=
          heading(
            'Recently added',
            `<button class="link" data-do="albums">${t('View all')}${icon('right', 16)}</button>`,
          ) + cards(others.slice(0, 6), true)
      if (songs?.length) html += heading('Tracks') + trackTable(songs)
    } else html = empty('No albums found', 'album', true)
  } else if (kind === 'albums') {
    html =
      heading(
        'Albums',
        `<select aria-label="${t('Albums')}" id="sort"><option value="newest">${t('Newest first')}</option>
      <option value="alphabeticalByName" ${sort === 'newest' ? '' : 'selected'}>${t('Album name')}</option></select>`,
      ) + (albums.length ? cards(albums) + moreButton : empty('No albums found'))
  } else if (kind === 'search') {
    html = `<h2>${t('Search')} <span class="dim">“${esc(id)}”</span></h2>`
    if (songs?.length) html += heading('Tracks') + trackTable(songs)
    if (albums.length) html += heading('Albums') + cards(albums)
    html +=
      !albums.length && !songs.length
        ? empty(t('No results') + ' · ' + t('Try another search.'), 'search')
        : moreButton
  } else if (kind === 'kids') {
    songs = kidsTracks.slice()
    html = `<section class="detail"><span class="cover"><img src="/art/kids.webp" alt=""></span>
      <div><small>${t('Playlist')}</small><h1>Kids</h1><p>${kidsCount()}</p>
      ${songs.length ? `<div class="actions">${primary('playAll', 'Play all')}${button('addAlbum', 'listadd', 'Add to queue', 'circle')}</div>` : ''}
      </div></section>` + (songs.length ? trackTable(songs) : empty('This playlist is empty.', 'songs'))
  } else if (kind === 'album') {
    const a = albums[0]
    html = `<section class="detail">${cover(a)}<div><small>${t('Album')}</small><h1>${esc(a.name)}</h1>
      <p>${esc(a.artist)} ${a.year ? ' · ' + esc(a.year) : ''}</p>
      ${songs.length ? `<div class="actions">${primary('playAll', 'Play all')}${button('addAlbum', 'listadd', 'Add to queue', 'circle')}</div>` : ''}
      </div></section>${songs.length ? trackTable(songs) : empty('No tracks in this album')}`
  } else {
    const playlist = playlists[id]
    const table = {
      queue: [queue.items, 'Queue is empty', 'queue'],
      likes: [likes, 'Like a song to keep it here.', 'heart'],
      recent: [recent, 'Your listening history will appear here.', 'history'],
      playlist: [playlist?.songs || [], 'Add songs using the track menu.', 'songs'],
    }
    const [items, message, symbol] = table[kind]
    songs = items.slice()
    const title = kind === 'playlist' ? playlist.name : t(routes[kind][1])
    html = `<div class="heading"><h2>${esc(title)}</h2>
      ${kind === 'playlist' ? `<button class="link" data-do="delete">${t('Delete playlist')}</button>` : ''}
      ${kind === 'queue' && songs.length ? `<button class="link" data-do="clear">${t('Clear')}</button>` : ''}</div>`
    if (kind !== 'queue' && songs.length) html += primary('playAll', 'Play all')
    html += songs.length ? trackTable(songs, kind === 'queue') : empty(message, symbol)
    html += `<p class="fine">${t('This session keeps your queue, likes and playlists in this tab. Reloading clears them.')}</p>`
  }
  content.innerHTML = html
  highlight()
}
function highlight() {
  if (!view) return
  document.querySelectorAll('.row').forEach((el) => {
    const i = Number(el.dataset.index)
    const active = view.kind === 'queue'
      ? i === queue.index
      : view.kind === 'kids' && songs[queue.index] === queue.song
        ? i === queue.index
        : songs[i]?.id === queue.song?.id
    el.classList.toggle('current', active)
    el.querySelector('.number').innerHTML = active && !audio.paused ? icon('wave', 16) : String(i + 1)
  })
}
function refreshList() {
  if (['likes', 'queue', 'recent', 'playlist'].includes(view?.kind)) render()
  else highlight()
}
function player() {
  const song = queue.song
  const disabled = song ? '' : 'disabled'
  $('#player').innerHTML = `<div class="identity">
    <button class="song" data-do="now" ${disabled}>${cover(song)}
    <span class="details"><b>${esc(song?.title || t('Select a song'))}</b><em id="playing" aria-live="polite"></em></span></button>
    ${song ? likeButton(song, 'now') : ''}</div>
    <div class="transport"><div class="controls">
      ${button('shuffle', 'shuffle', 'Shuffle', queue.shuffle ? 'active' : '', `aria-pressed="${queue.shuffle}"`, 18)}
      ${button('prev', 'prev', 'Previous', '', disabled, 22)}
      ${button('play', audio.paused ? 'play' : 'pause', audio.paused ? 'Play' : 'Pause', 'play', disabled, 22)}
      ${button('next', 'next', 'Next', '', disabled, 22)}
      ${button('repeat', 'repeat', queue.repeat === 2 ? 'Repeat one' : 'Repeat', queue.repeat ? 'active repeat' + queue.repeat : '', `aria-pressed="${Boolean(queue.repeat)}"`, 18)}
    </div><div class="timeline"><span id="elapsed"></span>
      <input type="range" min="0" max="1000" value="0" id="seek" aria-label="${t('Seek')}" ${disabled}>
      <span id="duration"></span></div></div>
    <div class="sound">${button('queue', 'queue', 'Queue', view?.kind === 'queue' ? 'active' : '')}
      ${button('mute', audio.muted || !audio.volume ? 'mute' : 'speaker', audio.muted || !audio.volume ? 'Unmute' : 'Mute')}
      <input type="range" min="0" max="100" value="${audio.muted ? 0 : Math.round(audio.volume * 100)}" aria-label="${t('Volume')}" id="volume">
      ${button('now', 'expand', 'Now playing', '', disabled, 17)}</div>`
  $('#volume').style.setProperty('--pct', $('#volume').value + '%')
  progress()
  playerStatus()
}
function playerStatus() {
  const play = $('#player [data-do=play]')
  if (!play) return
  const label = t(audio.paused ? 'Play' : 'Pause')
  play.setAttribute('aria-label', label)
  play.title = label
  play.innerHTML = icon(audio.paused ? 'play' : 'pause', 22)
  $('#playing').textContent = status
    ? t(status)
    : queue.song?.artist || t(live() ? 'Home Music' : 'Original previews')
  if ($('#nowPlay')) {
    $('#nowPlay').textContent = label
    $('#nowStatus').textContent = t(status || (audio.paused ? 'Paused' : 'Now playing'))
  }
  highlight()
}
function progress() {
  if (!$('#seek')) return
  const duration = Number.isFinite(audio.duration) && loaded ? audio.duration : queue.song?.duration || 0
  const position = loaded ? audio.currentTime : 0
  $('#elapsed').textContent = time(position)
  $('#duration').textContent = time(duration)
  $('#seek').value = duration ? Math.round((position / duration) * 1000) : 0
  $('#seek').style.setProperty('--pct', $('#seek').value / 10 + '%')
  $('#seek').setAttribute('aria-valuetext', time(position) + ' / ' + time(duration))
}
function loadCurrent(autoplay, position = 0) {
  audio.pause()
  audio.removeAttribute('src')
  audio.load()
  loaded = false
  status = ''
  player()
  if (view) refreshList()
  if (autoplay && queue.song) play(position)
  if (modal.open && $('#nowPlay')) nowPlaying()
}
function prepare() {
  if (loaded || !queue.song) return
  audio.src = live()
    ? apiRoot + 'stream?' + new URLSearchParams({ id: queue.song.id })
    : '/audio/' + queue.song.id + '.mp3'
  loaded = true
}
async function play(position = 0) {
  if (!queue.song || watchDialog.open) return
  if (audio.error) loaded = false
  prepare()
  if (position > 0) audio.currentTime = position
  status = 'Buffering…'
  playerStatus()
  const current = queue.song
  try {
    await audio.play()
  } catch (e) {
    if (e.name !== 'AbortError' && current === queue.song) playbackError()
  }
}
function playbackError() {
  status = 'Playback failed. Press play to retry.'
  toast(status)
  playerStatus()
  checkPlaybackSession()
}
function checkPlaybackSession() {
  const version = generation
  if (live())
    api('session')
      .then((info) => {
        if (!info.authenticated && generation === version && live()) handleFailure({ status: 401 })
      })
      .catch(() => {})
}
function advance(dir, ended = false) {
  if (queue.step(dir, ended)) loadCurrent(true)
  else if (ended) {
    status = 'End of queue'
    playerStatus()
  }
}
audio.ontimeupdate = audio.ondurationchange = progress
audio.onended = () => {
  if (!watchDialog.open) advance(1, true)
}
audio.onplay = () => {
  if (watchDialog.open) audio.pause()
}
audio.onwaiting = () => {
  if (!audio.paused) {
    status = 'Buffering…'
    playerStatus()
  }
}
audio.onpause = () => {
  if (!audio.error && !audio.ended) status = ''
  playerStatus()
}
audio.onplaying = () => {
  if (!queue.song) return
  status = ''
  recent = [queue.song, ...recent.filter((s) => s.id !== queue.song.id)].slice(0, 100)
  playerStatus()
  refreshList()
}
audio.onerror = () => {
  if (loaded && audio.error) playbackError()
}
document.addEventListener('input', (e) => {
  if (e.target.id === 'volume') {
    audio.muted = false
    audio.volume = Number(e.target.value) / 100
    e.target.style.setProperty('--pct', e.target.value + '%')
    const b = $('[data-do=mute]')
    b.innerHTML = icon(audio.volume ? 'speaker' : 'mute')
    b.title = t(audio.volume ? 'Mute' : 'Unmute')
    b.setAttribute('aria-label', b.title)
  } else if (e.target.id === 'seek' && queue.song) {
    prepare()
    const ratio = Number(e.target.value) / 1000
    audio.currentTime =
      ratio * (Number.isFinite(audio.duration) ? audio.duration : queue.song.duration || 0)
    progress()
  }
})
document.addEventListener('change', (e) => {
  if (e.target.id === 'sort') {
    sort = e.target.value
    loadPage()
  }
})

function showWatchControls() {
  if (!watching) return
  clearTimeout(watching.controlsTimer)
  watchDialog.classList.remove('watchQuiet')
  if (watching.immersive && !watching.video.paused && watching.video.readyState >= 3) {
    watching.controlsTimer = setTimeout(() => watchDialog.classList.add('watchQuiet'), 2600)
  }
}

function setWatchImmersive(immersive) {
  if (!watching) return
  watching.immersive = immersive
  watchDialog.classList.toggle('watchImmersive', immersive)
  const expand = $('[data-do=toggleWatchFullscreen]')
  expand.title = t(immersive ? 'Exit full screen' : 'Full screen')
  expand.setAttribute('aria-label', expand.title)
  $('.watchFullscreenText').textContent = expand.title
  watching.video.controlsList?.toggle('nofullscreen', immersive || document.fullscreenEnabled === true)
  $('.watchFullscreenIcon').innerHTML = icon(immersive ? 'collapse' : 'expand', 19)
  showWatchControls()
}

async function enterWatchFullscreen() {
  const current = watching
  if (!current || current.immersive) return
  setWatchImmersive(true)

  // Browsers without element fullscreen still get a viewport-sized viewer.
  if (!current.surface.requestFullscreen) return
  try {
    await current.surface.requestFullscreen()
  } catch {
    return
  }
  if (watching !== current || !current.immersive) {
    if (document.fullscreenElement === current.surface) document.exitFullscreen().catch(() => {})
    return
  }

  current.nativeFullscreen = true
  const orientation = screen.orientation
  if (orientation?.lock && matchMedia('(pointer: coarse) and (max-width: 900px)').matches) {
    try {
      await orientation.lock('landscape')
      if (watching === current && current.nativeFullscreen) current.orientationLocked = true
      else orientation.unlock()
    } catch {
      // Orientation lock is optional and may be disabled by the device.
    }
  }
}

function finishWatchFullscreen() {
  if (!watching) return
  watching.nativeFullscreen = false
  if (watching.orientationLocked) {
    screen.orientation.unlock()
    watching.orientationLocked = false
  }
  watchDialog.classList.remove('watchFill')
  $('[data-do=videoFit]').setAttribute('aria-pressed', 'true')
  $('[data-do=videoFill]').setAttribute('aria-pressed', 'false')
  setWatchImmersive(false)
}

function exitWatchFullscreen() {
  if (!watching) return
  const { surface, video } = watching
  finishWatchFullscreen()
  if ([surface, video].includes(document.fullscreenElement)) document.exitFullscreen().catch(() => {})
  if (video.webkitDisplayingFullscreen) video.webkitExitFullscreen?.()
}

document.addEventListener('fullscreenchange', () => {
  if (watching?.nativeFullscreen && document.fullscreenElement !== watching.surface) {
    finishWatchFullscreen()
  }
})
for (const event of ['pointermove', 'pointerdown', 'keydown']) {
  watchDialog.addEventListener(event, showWatchControls)
}

function closeVideo() {
  if (!watching) return
  exitWatchFullscreen()
  const { video } = watching
  watching = null
  video.pause()
  video.removeAttribute('src')
  video.load()
  watchDialog.close()
  watchDialog.replaceChildren()
}

function watchVideo(index) {
  const song = songs[index]
  if (!live() || view.kind !== 'kids' || song?.hasVideo !== true) return
  const position = loaded && queue.song?.id === song.id && !audio.ended ? audio.currentTime : 0
  audio.pause()
  closeVideo()
  watchDialog.innerHTML = `<div id="watchSurface"><div class="dialoghead watchHeader">
    <h2 id="watchTitle">${esc(song.title)}</h2>
    <div class="watchTools">
      <div class="watchSizing" role="group" aria-label="${t('Video size')}">
        <button type="button" data-do="videoFit" aria-pressed="true">${t('Fit')}</button>
        <button type="button" data-do="videoFill" aria-pressed="false">${t('Fill')}</button>
      </div>
      <button type="button" class="secondary watchFullscreen" data-do="toggleWatchFullscreen" aria-label="${t('Full screen')}" title="${t('Full screen')}">
        <span class="watchFullscreenIcon">${icon('expand', 19)}</span><span class="watchFullscreenText">${t('Full screen')}</span>
      </button>
      ${button('closeVideo', 'close', 'Close')}
    </div>
    </div>
    <video id="watchVideo" playsinline controls preload="metadata" controlslist="nodownload" disablepictureinpicture aria-label="${esc(t('Video'))}"></video>
    <div class="watchOverlay">
    <p id="watchStatus" aria-live="polite"></p>
    <div class="watchFooter">
      ${song.hasNoLyricsVideo === true ? `<button type="button" class="secondary" data-do="toggleLyrics" aria-label="${t('Lyrics')}" aria-pressed="true">${t('Lyrics on')}</button>` : ''}
      <button type="button" class="secondary" data-do="retryVideo" hidden>${t('Try again')}</button>
      ${primary('listenVideo', 'Listen', 'songs')}
    </div></div></div>`
  const video = $('#watchVideo')
  watching = { index, song, video, surface: $('#watchSurface'), lyrics: true }
  video.addEventListener('loadedmetadata', () => {
    if (watching?.video === video) $('#watchStatus').textContent = ''
  })
  video.addEventListener('error', () => {
    if (watching?.video !== video) return
    $('#watchStatus').textContent = t('Could not play this video.')
    $('[data-do=retryVideo]').hidden = false
    checkPlaybackSession()
  })
  video.addEventListener('play', () => {
    if (!watchDialog.open || document.hidden) video.pause()
  })
  for (const event of ['playing', 'pause', 'ended', 'waiting']) {
    video.addEventListener(event, showWatchControls)
  }
  watchDialog.showModal()
  setWatchImmersive(false)
  loadVideo(position)
}

function loadVideo(position = 0, autoplay = true) {
  if (!watching || !watchDialog.open) return
  const { song, video, lyrics } = watching
  $('#watchStatus').textContent = t('Loading…')
  $('[data-do=retryVideo]').hidden = true
  const params = new URLSearchParams({ id: song.id })
  if (!lyrics) params.set('lyrics', 'off')
  video.src = apiRoot + 'video?' + params
  if (position > 0) video.currentTime = position
  // The user can use the native Play control if the browser declines autoplay.
  if (autoplay) video.play().catch(() => {})
}

watchDialog.addEventListener('cancel', (e) => {
  e.preventDefault()
  if (watching?.immersive) exitWatchFullscreen()
  else closeVideo()
})
watchDialog.addEventListener('close', () => {
  if (!watchDialog.open) closeVideo()
})
document.addEventListener('visibilitychange', () => {
  if (document.hidden) watching?.video.pause()
})
window.addEventListener('pagehide', closeVideo)

function dialog(title, html) {
  modal.innerHTML = `<div class="dialoghead"><h2 id="dialog-title">${esc(title)}</h2>${button('close', 'close', 'Close')}</div>${html}`
  if (!modal.open) modal.showModal()
  modal.querySelector('input')?.focus()
}
function accountDialog() {
  const hint = `<p class="fine">${t('This session keeps your queue, likes and playlists in this tab. Reloading clears them.')}</p>`
  const origin = `<p class="origin">${esc(session.server)}</p>`
  if (live()) {
    dialog(
      t('Home Music'),
      `<b>${esc(session.username)}</b>${origin}${hint}<button class="secondary" data-do="logout">${t('Sign out')}</button>`,
    )
  } else {
    dialog(
      t('Home Music'),
      (session.configured
        ? `
      <p>${t('Sign in to your Navidrome library.')}</p>${origin}
      <form id="login" method="post">
        <label>${t('Username')}<input autocomplete="username" required name="username" maxlength="255"></label>
        <label>${t('Password')}<input autocomplete="current-password" type="password" required name="password"></label>
        <p id="error" role="alert"></p>
        <button class="primary">${t('Sign in')}</button>
      </form>`
        : `<p id="error">${t('Set OG_SERVER to your Navidrome HTTPS address and restart the web player.')}</p>`) +
        hint,
    )
  }
}
function createDialog(song) {
  selected = song
  dialog(
    t('New playlist'),
    `<form id="create">
    <label>${t('Name')}<input required name="name" maxlength="72" pattern=".*\\S.*"></label>
    <p id="error" role="alert"></p><button class="primary">${t('Create')}</button></form>`,
  )
}
function option(action, symbol, text) {
  return `<button class="navitem" data-do="${action}">${icon(symbol)}<span>${esc(text)}</span></button>`
}
function menu(song) {
  selected = song
  dialog(
    song.title,
    option('insert', 'next', t('Play next')) +
      option('append', 'queue', t('Add to queue')) +
      option('save', 'listadd', t('Add to playlist')) +
      (view.kind === 'playlist' ? option('drop', 'close', t('Remove')) : ''),
  )
}
function nowPlaying() {
  if (!queue.song) return
  dialog(
    t('Now playing'),
    `<div class="now">${cover(queue.song)}
    <h2>${esc(queue.song.title)}</h2><p>${esc(queue.song.artist)} · ${esc(queue.song.album)}</p>
    <p id="nowStatus" aria-live="polite"></p>
    <div class="controls">${button('prev', 'prev', 'Previous')}
      <button id="nowPlay" class="primary" data-do="play"></button>${button('next', 'next', 'Next')}</div></div>`,
  )
  playerStatus()
}
const tabs = typeof BroadcastChannel === 'function' ? new BroadcastChannel('og-session') : null
if (tabs) tabs.onmessage = () => location.reload()
document.addEventListener('submit', async (e) => {
  e.preventDefault()
  const form = e.target
  const data = Object.fromEntries(new FormData(form))
  if (form.id === 'login') {
    if (pending) return
    pending = true
    form.querySelector('button').disabled = true
    $('#error').textContent = t('Loading…')
    try {
      const next = await api('login', {}, data)
      resetLibrary({ ...session, ...next })
      tabs?.postMessage('changed')
    } catch (e) {
      form.querySelector('#error').textContent = errorText(e)
    } finally {
      pending = false
      form.querySelector('button').disabled = false
    }
  } else if (form.id === 'create') {
    const name = data.name.trim()
    if (!name) return
    if (playlists.some((p) => p.name === name)) {
      $('#error').textContent = t('Playlist name already in use.')
      return
    }
    playlists.push({ name, songs: selected ? [selected] : [] })
    sidebar()
    navigate('playlist', playlists.length - 1)
  }
})
modal.addEventListener('close', () => {
  if (!modal.open) modal.replaceChildren()
})
modal.addEventListener('cancel', (e) => {
  if (pending) e.preventDefault()
})
modal.addEventListener('click', (e) => {
  if (e.target === modal && !pending) {
    const rect = modal.getBoundingClientRect()
    if (e.clientX < rect.left || e.clientX > rect.right || e.clientY < rect.top || e.clientY > rect.bottom)
      modal.close()
  }
})
async function action(raw, target) {
  const [op, value] = raw.split(':')
  const i = Number(value)
  const song = value === 'now' ? queue.song : songs?.[i]
  const wasPlaying = !audio.paused
  if (pending) return
  if (op !== 'menu') document.body.classList.remove('menu')
  switch (op) {
    case 'menu':
      document.body.classList.toggle('menu')
      break
    case 'close':
      modal.close()
      break
    case 'language':
      dialog(t('Language'), languages.map((l, j) => option('lang:' + j, 'globe', l)).join(''))
      break
    case 'lang':
      setLanguage(i)
      try {
        localStorage.setItem('ogLanguage', String(i))
      } catch {}
      shell()
      showPage()
      break
    case 'account':
      accountDialog()
      break
    case 'logout':
      audio.pause()
      try {
        await api('logout', {}, {})
      } catch (error) {
        accountDialog()
        modal.querySelector('p').textContent = errorText(error)
        return
      }
      resetLibrary({ ...session, authenticated: false, username: null })
      tabs?.postMessage('changed')
      break
    case 'create':
      createDialog(null)
      break
    case 'saveNew':
      createDialog(selected)
      break
    case 'delete':
      dialog(
        t('Delete playlist'),
        `<p>${esc(playlists[view.id].name)}</p><button class="secondary" data-do="confirm">${t('Delete playlist')}</button>`,
      )
      break
    case 'confirm':
      playlists.splice(view.id, 1)
      pages = []
      cursor = -1
      sidebar()
      navigate('home')
      break
    case 'retryKids':
      await showKidsShortcut()
      break
    case 'playKids':
      if (!live() || !kidsTracks.length) return
      queue.replace(kidsTracks)
      loadCurrent(true)
      break
    case 'kids':
      if (live()) navigate('kids')
      break
    case 'playlist':
      navigate('playlist', i)
      break
    case 'queue':
    case 'likes':
    case 'recent':
    case 'home':
    case 'albums':
      navigate(op)
      break
    case 'back':
    case 'forward':
      cursor += op === 'back' ? -1 : 1
      showPage()
      break
    case 'retry':
      loadPage()
      break
    case 'more':
      target.disabled = true
      await loadPage(true)
      break
    case 'hero':
      heroIndex = i
      loadPage()
      break
    case 'album':
      navigate('album', albums[i].id)
      break
    case 'trackAlbum':
      navigate('album', song.albumId)
      break
    case 'albumPlay': {
      const version = generation
      const ticket = requestId
      const details = await library('album', { id: albums[i].id })
      if (version !== generation || ticket !== requestId) return
      if (!details.songs.length) return toast('No tracks in this album')
      queue.replace(details.songs)
      loadCurrent(true)
      break
    }
    case 'watch':
      watchVideo(i)
      break
    case 'closeVideo':
      closeVideo()
      break
    case 'toggleWatchFullscreen':
      if (watching?.immersive) exitWatchFullscreen()
      else await enterWatchFullscreen()
      break
    case 'videoFit':
    case 'videoFill':
      watchDialog.classList.toggle('watchFill', op === 'videoFill')
      $('[data-do=videoFit]').setAttribute('aria-pressed', String(op === 'videoFit'))
      $('[data-do=videoFill]').setAttribute('aria-pressed', String(op === 'videoFill'))
      showWatchControls()
      break
    case 'retryVideo':
      loadVideo(watching?.video.currentTime)
      break
    case 'toggleLyrics': {
      if (watching?.song.hasNoLyricsVideo !== true) return
      const { video } = watching
      watching.lyrics = !watching.lyrics
      target.textContent = t(watching.lyrics ? 'Lyrics on' : 'Lyrics off')
      target.setAttribute('aria-pressed', String(watching.lyrics))
      loadVideo(video.ended ? 0 : video.currentTime, !video.paused)
      break
    }
    case 'listenVideo': {
      if (!watching) return
      const { index, video, song: videoSong } = watching
      const position = video.ended ? 0 : video.currentTime
      closeVideo()
      if (!live() || view.kind !== 'kids' || songs[index] !== videoSong) return
      queue.replace(songs, index)
      loadCurrent(true, position)
      break
    }
    case 'listen':
      if (view.kind !== 'kids' || song?.hasVideo !== true) return
      queue.replace(songs, i)
      loadCurrent(true)
      break
    case 'playAll':
    case 'song':
      if (op === 'song' && view.kind === 'queue') {
        queue.index = i
        queue.resetOrder()
      } else queue.replace(songs, op === 'song' ? i : 0)
      loadCurrent(true)
      break
    case 'like': {
      const item = song
      likes = liked(item) ? likes.filter((s) => s.id !== item.id) : [item, ...likes]
      if (songs?.length || view.kind === 'likes') render()
      player()
      break
    }
    case 'options':
      menu(song)
      break
    case 'addAlbum':
      queue.append(songs)
      player()
      toast('Added')
      break
    case 'append':
    case 'insert':
      queue.add(selected, op === 'insert')
      modal.close()
      player()
      toast('Added')
      break
    case 'save':
      dialog(
        t('Add to playlist'),
        option('saveNew', 'add', t('New playlist')) +
          playlists.map((p, j) => option('saveTo:' + j, 'songs', p.name)).join(''),
      )
      break
    case 'saveTo':
      modal.close()
      if (playlists[i].songs.some((s) => s.id === selected.id)) return toast('Already added')
      playlists[i].songs.push(selected)
      sidebar()
      refreshList()
      toast('Added')
      break
    case 'drop':
      playlists[view.id].songs = playlists[view.id].songs.filter((s) => s.id !== selected.id)
      sidebar()
      modal.close()
      render()
      break
    case 'up':
    case 'down':
      queue.move(i, i + (op === 'up' ? -1 : 1))
      render()
      break
    case 'remove': {
      const current = queue.index === i
      queue.remove(i)
      if (current) loadCurrent(wasPlaying)
      else render()
      break
    }
    case 'clear':
      queue.replace([])
      loadCurrent(false)
      break
    case 'play':
      if (audio.paused && status === 'End of queue') {
        queue.replace(queue.items)
        loadCurrent(true)
      } else if (audio.paused) play()
      else audio.pause()
      break
    case 'prev':
    case 'next':
      advance(op === 'next' ? 1 : -1)
      break
    case 'shuffle':
      queue.shuffle = !queue.shuffle
      player()
      break
    case 'repeat':
      queue.repeat = (queue.repeat + 1) % 3
      player()
      break
    case 'mute':
      if (!audio.volume) {
        audio.volume = lastVolume
        audio.muted = false
      } else audio.muted = !audio.muted
      player()
      break
    case 'now':
      nowPlaying()
      break
  }
}
document.addEventListener('click', (e) => {
  const btn = e.target.closest('[data-do]')
  if (document.body.classList.contains('menu') && !e.target.closest('#sidebar, #mobile')) {
    document.body.classList.remove('menu')
    return
  }
  if (btn) action(btn.dataset.do, btn).catch(handleFailure)
  else document.body.classList.remove('menu')
})
document.addEventListener('keydown', (e) => {
  if (modal.open || watchDialog.open || e.ctrlKey || e.metaKey || e.altKey) return
  if (e.key === 'Escape') document.body.classList.remove('menu')
  if (e.target.closest('input,select,textarea')) return
  if (e.key === '/') {
    e.preventDefault()
    $('#search')?.focus()
  }
  if (e.code === 'Space' && !e.target.closest('button')) {
    e.preventDefault()
    if (!e.repeat) action('play')
  }
})
async function start() {
  try {
    resetLibrary(await api('session'))
    if (hosted && session.configured && !live()) accountDialog()
  } catch {
    content.innerHTML =
      empty('Could not reach the library. Check the server and try again.', 'server') +
      `<button class="secondary load" id="restart">${t('Try again')}</button>`
    $('#restart').onclick = start
  }
}
start()
