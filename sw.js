/* Service worker: офлайн-режим для «Бонусных карт» */
const CACHE = 'bonus-cards-v3';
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
      // cache: 'reload' — забираем свежие файлы с сервера, даже если в HTTP-кэше браузера лежит старая версия
      .then((cache) => cache.addAll(ASSETS.map((url) => new Request(url, { cache: 'reload' }))))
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

async function cachedNavigation() {
  return (await caches.match('./index.html')) || (await caches.match('./'));
}

// Свежая страница из сети: обновляем кэш для следующего запуска
async function refreshNavigation(request) {
  try {
    const fresh = await fetch(request);
    if (fresh && fresh.ok) {
      const cache = await caches.open(CACHE);
      await cache.put('./index.html', fresh.clone());
    }
    return fresh;
  } catch (e) {
    return null;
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

  // Страница политики конфиденциальности не часть приложения — отдаём её напрямую из сети
  if (url.pathname.endsWith('/privacy.html')) return;

  if (req.mode === 'navigate') {
    // Навигация: сначала мгновенно отдаём сохранённую страницу (работает и без сети, и при слабом сигнале),
    // свежую версию в фоне скачиваем и кладём в кэш для следующего открытия.
    // Если кэша ещё нет (первый визит) — ждём сеть.
    const network = refreshNavigation(req);
    event.waitUntil(network);
    event.respondWith(
      cachedNavigation().then((cached) => {
        if (cached) return cached;
        return network.then((fresh) => fresh || cachedNavigation()).then((res) => res || new Response(
          'Нет подключения к сети, а сохранённой копии приложения ещё нет. Откройте сайт один раз с интернетом — дальше он заработает офлайн.',
          { status: 503, headers: { 'Content-Type': 'text/plain; charset=utf-8' } }
        ));
      })
    );
    return;
  }
  event.respondWith(handleAsset(req));
});
