const records = [
  ['Afterglow', 'Mira Vale', 2026, 'Afterglow', 'First Light', 'Violet Hour'],
  ['Velvet Echoes', 'Rin Aoki', 2025, 'Bloom'],
  ['Tides', 'North Atlantic', 2024, 'Undertow'],
  ['Blue in Gold', 'Elliot James Trio', 2025, 'Half Past Four'],
  ['Night Transit', 'Leo Park', 2026, 'Line Eleven'],
  ['Soft Focus', 'Elise Moon', 2023, 'Reflections'],
  ['Evergreen', 'The Slow Pines', 2024, 'In the Clearing'],
  ['Motion Studies', 'Arden', 2025, 'Paper Wings'],
  ['Sun Cycle', 'Casa Nova', 2024, 'Juniper'],
  ['Luminous', 'Aurelia', 2025, 'Bioluminescence'],
]
export const samples = []
export const albums = records.map(([name, artist, year, ...titles], n) => {
  const id = String(n)
  titles.forEach((title, i) =>
    samples.push({
      title,
      album: name,
      artist,
      albumId: id,
      track: i + 1,
      duration: 8,
      id: String(samples.length),
      coverArt: id,
    }),
  )
  return { id, name, artist, year, songCount: titles.length, coverArt: id }
})

export function preview(endpoint, { id, q, offset = 0, size = 24, type } = {}) {
  const page = (a) => a.slice(offset, offset + size)
  if (endpoint === 'album')
    return {
      album: albums.find((a) => a.id === id),
      songs: samples.filter((s) => s.albumId === id),
    }
  if (endpoint === 'search') {
    const matches = (item) =>
      [item.album, item.title, item.artist, item.name].some((text) =>
        text?.toLowerCase().includes(q.toLowerCase()),
      )
    return { albums: page(albums.filter(matches)), songs: page(samples.filter(matches)) }
  }
  const all = [...albums]
  if (type === 'alphabeticalByName') all.sort((a, b) => a.name.localeCompare(b.name))
  return { albums: page(all) }
}

export function time(seconds) {
  const s = Number.isFinite(seconds) && seconds > 0 ? Math.floor(seconds) : 0
  return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0')
}

// Occurrences get separate queue entries, including duplicate songs.
export class Queue {
  items = []
  index = -1
  repeat = 0
  #shuffle = false
  get shuffle() {
    return this.#shuffle
  }
  set shuffle(value) {
    this.#shuffle = value
    this.resetOrder()
  }
  past = []
  remaining = []
  get song() {
    return this.items[this.index]
  }
  replace(songs, index = 0) {
    this.items = [...songs]
    this.index = this.items[index] ? index : -1
    this.resetOrder()
  }
  resetOrder() {
    this.past = []
    this.remaining = this.items.map((_, i) => i).filter((i) => i !== this.index)
    if (this.shuffle) {
      for (let i = this.remaining.length - 1; i > 0; i--) {
        const j = Math.floor(Math.random() * (i + 1))
        ;[this.remaining[i], this.remaining[j]] = [this.remaining[j], this.remaining[i]]
      }
    }
  }
  add(song, next) {
    this.items.splice(next ? this.index + 1 : this.items.length, 0, song)
    if (this.index < 0) this.index = 0
    this.resetOrder()
    if (next && this.shuffle && this.items.length > 1)
      this.remaining.push(...this.remaining.splice(this.remaining.indexOf(this.index + 1), 1))
  }
  append(songs) {
    this.items = this.items.concat(songs)
    if (this.index < 0 && this.items.length) this.index = 0
    this.resetOrder()
  }
  move(i, j) {
    if (!this.items[i] || !this.items[j]) return
    ;[this.items[i], this.items[j]] = [this.items[j], this.items[i]]
    if (this.index === i) this.index = j
    else if (this.index === j) this.index = i
    this.resetOrder()
  }
  remove(i) {
    if (!this.items[i]) return
    this.items.splice(i, 1)
    if (this.index > i || this.index >= this.items.length) this.index--
    this.resetOrder()
  }
  step(direction, ended = false) {
    if (!this.song) return false
    if (ended && this.repeat === 2) return true
    if (this.shuffle && this.items.length > 1) {
      if (direction < 0 && this.past.length) {
        this.remaining.push(this.index)
        this.index = this.past.pop()
        return true
      }
      if (!this.remaining.length) {
        if (ended && !this.repeat) return false
        this.resetOrder()
      }
      this.past.push(this.index)
      this.index = this.remaining.pop()
      return true
    }
    if (ended && !this.repeat && this.index === this.items.length - 1) return false
    this.index = (this.index + direction + this.items.length) % this.items.length
    return true
  }
}
