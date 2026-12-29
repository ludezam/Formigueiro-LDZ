// Increment this version when changing any bundled game files.
const CACHE_PREFIX = 'formigueiro-ldz-jogar-';
const CACHE = CACHE_PREFIX + 'v3';
const FILES = [
  './', './index.html', './styles.css?v=0264', './app.js?v=0264',
  './game-engine.js?v=0263', './renderer.js?v=0263', './content-pack.js?v=0263', './pwa.js', './manifest.webmanifest',
  './assets/ant-icon.png?v=027', './assets/home-mascot.jpg?v=027',
  './assets/pwa-192.png?v=027', './assets/pwa-512.png?v=027', './assets/pwa-maskable-512.png?v=027',
  './assets/formigueiro_ant_steps.wav', './assets/formigueiro_block_pick.wav',
  './assets/formigueiro_group_done.wav', './assets/formigueiro_lose_soft.wav',
  './assets/formigueiro_music_wood.wav', './assets/formigueiro_win_party.wav'
];
self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(FILES.map(path => new Request(path, { cache: 'reload' })))).then(() => self.skipWaiting()));
});
self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(
    keys.filter(key => key.startsWith(CACHE_PREFIX) && key !== CACHE).map(key => caches.delete(key))
  )).then(() => self.clients.claim()));
});
async function cachedResponse(request) {
  const cache = await caches.open(CACHE);
  const cached = await cache.match(request.url);
  if (!cached) return fetch(request);
  const range = request.headers.get('range');
  if (!range || !new URL(request.url).pathname.endsWith('.wav')) return cached;
  const bytes = await cached.arrayBuffer();
  const match = /^bytes=(\d+)-(\d*)$/.exec(range);
  const start = match ? Number(match[1]) : -1;
  const end = match && match[2] ? Math.min(Number(match[2]), bytes.byteLength - 1) : bytes.byteLength - 1;
  if (start < 0 || start > end || start >= bytes.byteLength) {
    return new Response(null, { status: 416, headers: { 'Content-Range': 'bytes */' + bytes.byteLength } });
  }
  return new Response(bytes.slice(start, end + 1), {
    status: 206,
    headers: {
      'Content-Type': 'audio/wav', 'Accept-Ranges': 'bytes',
      'Content-Range': 'bytes ' + start + '-' + end + '/' + bytes.byteLength,
      'Content-Length': String(end - start + 1)
    }
  });
}
self.addEventListener('fetch', event => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin || !url.href.startsWith(self.registration.scope)) return;
  if (request.mode === 'navigate') {
    event.respondWith(fetch(request).catch(async () => (await caches.open(CACHE)).match('./index.html')));
  } else {
    event.respondWith(cachedResponse(request));
  }
});
