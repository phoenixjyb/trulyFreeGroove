// Single, local icon set. Accessible names live on the containing controls.
const paths = {
  home: 'M3 10 12 3l9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z',
  album:
    'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0ZM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0ZM5.8 12a6 6 0 0 1 4-5.8',
  library: 'M4 4v16M9 4v16M14 5l5-1 3 15-5 1z',
  songs:
    'M9 18V5l12-2v13M9 9l12-2M9 18a3.5 3 0 1 1-7 0 3.5 3 0 1 1 7 0M21 16a3.5 3 0 1 1-7 0 3.5 3 0 1 1 7 0',
  heart:
    'M20.7 5.8a5.4 5.4 0 0 0-7.7 0l-1 1-1-1a5.45 5.45 0 0 0-7.7 7.7L12 22l8.7-8.5a5.4 5.4 0 0 0 0-7.7Z',
  history: 'M3 4v6h6M3 10a9 9 0 1 1 2 8M12 7v6l3 2',
  search: 'M18 10.5A7.5 7.5 0 1 1 3 10.5a7.5 7.5 0 1 1 15 0ZM16 16l5 5',
  video: 'M3 5h18v14H3zM10 9l5 3-5 3z',
  play: 'M6 4.6Q6 3 7.5 3.9l13 7.3q1.3.8 0 1.6l-13 7.3Q6 21 6 19.4Z',
  pause: 'M5 4h5v16H5zM14 4h5v16h-5z',
  next: 'M18 4h2v16h-2zM4 5l12 7-12 7Z',
  prev: 'M4 4h2v16H4zM20 5 8 12l12 7Z',
  shuffle: 'M3 6h3c5 0 7 12 12 12h3m-3-3 3 3-3 3M3 18h3q2.4 0 4-3M14 9q2-3 4-3h3m-3-3 3 3-3 3',
  repeat: 'M17 2l4 4-4 4M21 6H7a4 4 0 0 0-4 4v2m4 10-4-4 4-4m-4 4h14a4 4 0 0 0 4-4v-2',
  queue: 'M3 5h18M3 12h11M3 19h8M17 11l5 4-5 4z',
  speaker: 'M3 9v6h4l5 4V5L7 9zM16 8a6 6 0 0 1 0 8M19 5a10 10 0 0 1 0 14',
  mute: 'M3 9v6h4l5 4V5L7 9zM16 9l6 6m-6 0 6-6',
  left: 'm15 5-7 7 7 7',
  right: 'm9 5 7 7-7 7',
  up: 'm5 15 7-7 7 7',
  down: 'm5 9 7 7 7-7',
  add: 'M12 4v16M4 12h16',
  close: 'M5 5l14 14M5 19 19 5',
  more: 'M4 12h.1m7.9 0h.1m7.9 0h.1',
  menu: 'M3 6h18M3 12h18M3 18h18',
  globe: 'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0ZM2 12h20M12 2q-9 10 0 20 9-10 0-20',
  server: 'M3 4h18v6H3zM3 14h18v6H3zM6 7h1m-1 10h1',
  user: 'M16 8a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21v-2a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v2',
  wave: 'M2 10v4m5-8v12m5-16v20M17 6v12m5-8v4',
  collapse: 'M21 3l-7 7m0-6v6h6M3 21l7-7m-6 0h6v6',
  expand: 'M14 3h7v7M3 14v7h7M21 3l-7 7m-4 4-7 7',
  check: 'm4 12 5 5L20 6',
  listadd: 'M3 5h18M3 11h10M3 17h7m7-5v10m-5-5h10',
}
export function icon(name, size = 20, filled = false) {
  const solid = ['play', 'prev', 'next', 'pause'].includes(name)
  return `<svg aria-hidden="true" width="${size}" height="${size}" viewBox="0 0 24 24" fill="${solid || filled ? 'currentColor' : 'none'}" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="${solid ? 0.8 : name === 'more' ? 3.4 : 1.8}"><path d="${paths[name]}"/></svg>`
}
