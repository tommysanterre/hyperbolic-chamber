const CACHE_NAME = "picotine-v2";

const PRECACHE_ASSETS = [
  "./",
  "./index.html",
  "./styles.css",
  "./manifest.webmanifest",
  "./js/app.js",
  "./js/icons.js",
  "./js/logic.js",
  "./js/routine.js",
  "./js/storage.js",
  "./assets/apple-touch-icon.png",
  "./assets/favicon-32.png",
  "./assets/icon-192.png",
  "./assets/icon-512.png",
  "./assets/fonts/fraunces-latin.woff2",
  "./assets/fonts/fraunces-latin-ext.woff2",
  "./assets/fonts/plus-jakarta-sans-latin.woff2",
  "./assets/fonts/plus-jakarta-sans-latin-ext.woff2",
  "./assets/movement_respiration_epaules.webp",
  "./assets/movement_assis_debout.webp",
  "./assets/movement_bascules_genoux.webp",
  "./assets/movement_pont_fessier.webp",
  "./assets/movement_bascules_bassin.webp",
  "./assets/movement_montees_pointes.webp",
  "./assets/movement_mobilite_nuque.webp",
  "./assets/movement_glisses_talon.webp",
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(CACHE_NAME)
      .then((cache) => cache.addAll(PRECACHE_ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== CACHE_NAME)
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  if (event.request.method !== "GET") return;
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) return;

  event.respondWith(
    caches.match(event.request).then((cached) => {
      if (cached) return cached;
      return fetch(event.request)
        .then((response) => {
          if (response && response.ok && response.type === "basic") {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
          }
          return response;
        })
        .catch(() => caches.match("./index.html"));
    })
  );
});
