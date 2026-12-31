import assert from 'node:assert/strict'
import test from 'node:test'
import { Queue, samples, preview, time } from '../public/library.js'

test('The preview supports album, artist and title search and paging', () => {
  assert.equal(preview('album', { id: '0' }).songs.length, 3)
  assert.equal(preview('search', { q: 'mira vale' }).songs.length, 3)
  assert.equal(preview('search', { q: 'tides' }).albums[0].id, '2')
  assert.equal(preview('search', { q: 'line ELEVEN' }).songs.length, 1)
  assert.deepEqual(preview('search', { q: 'nothing here' }), { albums: [], songs: [] })
  assert.equal(preview('albums', { offset: 2, size: 1 }).albums[0].id, '2')
  assert.equal(time(61.5), '1:01')
  assert.equal(time(Infinity), '0:00')
})
test('Moving and removing duplicates tracks the playing occurrence', () => {
  const q = new Queue()
  q.replace([samples[0], samples[1], samples[0]], 2)
  q.move(2, 1)
  assert.equal(q.index, 1)
  q.remove(0)
  assert.equal(q.index, 0)
  assert.equal(q.song, samples[0])
  q.remove(0)
  assert.equal(q.song, samples[1])
  q.remove(0)
  assert.equal(q.index, -1)
  assert.equal(q.step(1), false)
})
test('Repeat one applies on end only, repeat all wraps', () => {
  const q = new Queue()
  q.replace(samples, samples.length - 1)
  assert.equal(q.step(1, true), false)
  q.repeat = 1
  assert.equal(q.step(1, true), true)
  assert.equal(q.index, 0)
  q.repeat = 2
  assert.equal(q.step(1, true), true)
  assert.equal(q.index, 0)
  q.step(1)
  assert.equal(q.index, 1)
})
test('Shuffle plays each song once and previous respects play order', () => {
  const q = new Queue()
  q.replace(samples.slice(0, 10))
  q.shuffle = true
  const seen = new Set([q.song])
  q.add(samples[10], true)
  q.step(1)
  assert.equal(q.song, samples[10])
  q.step(-1)
  assert.equal(q.song, samples[0])
  for (let i = 0; i < 10; i++) {
    assert.equal(q.step(1, true), true)
    seen.add(q.song)
  }
  assert.equal(seen.size, 11)
  assert.equal(q.step(1, true), false)
})
test('Next inserts after current and add appends without selecting the new item', () => {
  const q = new Queue()
  q.add(samples[0], false)
  q.append(samples.slice(1, 3))
  q.add(samples[3], true)
  assert.equal(q.song, samples[0])
  q.step(1)
  assert.equal(q.song, samples[3])
  q.step(1)
  assert.equal(q.song, samples[1])
})
