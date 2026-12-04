const CACHE_NAME = "picotine-v3";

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
  "./assets/movement_respiration_epaules_debut.webp",
  "./assets/movement_respiration_epaules_fin.webp",
  "./assets/movement_assis_debout_debut.webp",
  "./assets/movement_assis_debout_fin.webp",
  "./assets/movement_bascules_genoux_debut.webp",
  "./assets/movement_bascules_genoux_fin.webp",
  "./assets/movement_pont_fessier_debut.webp",
  "./assets/movement_pont_fessier_fin.webp",
  "./assets/movement_bascules_bassin_debut.webp",
  "./assets/movement_bascules_bassin_fin.webp",
  "./assets/movement_montees_pointes_debut.webp",
  "./assets/movement_montees_pointes_fin.webp",
  "./assets/movement_mobilite_nuque_debut.webp",
  "./assets/movement_mobilite_nuque_fin.webp",
  "./assets/movement_glisses_talon_debut.webp",
  "./assets/movement_glisses_talon_fin.webp",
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
