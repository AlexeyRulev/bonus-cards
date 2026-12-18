/* Service worker: офлайн-режим для «Бонусных карт» */
const CACHE = 'bonus-cards-v1';
const ASSETS = [
  './',
  './index.html',
  './styles.css',
  './app.js',
  './presets.js',
  './manifest.webmanifest',
  './vendor/JsBarcode.all.min.js',
  './vendor/qrcode.js',
  './icons/icon-192.png',
  './icons/icon-512.png',
  './icons/icon-maskable-512.png',
  './icons/apple-touch-icon.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE)
      .then((cache) => cache.addAll(ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

// Навигация: сначала сеть (чтобы всегда получать свежий index.html), офлайн — из кэша
async function handleNavigate(request) {
  try {
    const fresh = await fetch(request);
    if (fresh && fresh.ok) {
      const copy = fresh.clone();
      caches.open(CACHE).then((cache) => cache.put('./index.html', copy));
    }
    return fresh;
  } catch (e) {
    return (await caches.match('./index.html')) || (await caches.match(request));
  }
}

// Статические файлы: сразу из кэша (быстро и офлайн),
// а в фоне подтягиваем свежую версию с сервера — чтобы обновления приложения доходили
async function handleAsset(request) {
  const cached = await caches.match(request, { ignoreSearch: true });
  const network = fetch(request).then((res) => {
    if (res && res.ok) {
      const copy = res.clone();
      caches.open(CACHE).then((cache) => cache.put(request, copy));
    }
    return res;
  });
  if (cached) {
    network.catch(() => { /* нет сети — остаёмся на кэше */ });
    return cached;
  }
  return network;
}

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  if (req.mode === 'navigate') {
    event.respondWith(handleNavigate(req));
    return;
  }
  event.respondWith(handleAsset(req));
});
