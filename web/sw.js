/* Service Worker: macht die Web-Version offline nutzbar (App-Dateien + Python). */
const CACHE = "code-schule-v3";
const SHELL = [
  "./", "index.html", "css/app.css", "js/app.js", "js/runners.js", "manifest.webmanifest", "icons/icon.svg",
  "courses/curriculum.js", "courses/javascript.js", "courses/python.js", "courses/c.js", "courses/cpp.js",
  "courses/java.js", "courses/csharp.js", "courses/go.js", "courses/rust.js"
];
self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== CACHE).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url);
  if (e.request.method !== "GET" || url.hostname === "wandbox.org") return; // Compiler immer online
  const sameOrigin = url.origin === location.origin;
  const pyodide = url.hostname === "cdn.jsdelivr.net" && url.pathname.startsWith("/pyodide/");
  if (!sameOrigin && !pyodide) return;
  // App-Dateien: erst Netz (damit Updates ankommen), sonst Cache. Pyodide: erst Cache.
  if (sameOrigin && !url.pathname.includes("/vendor/")) {
    e.respondWith(fetch(e.request).then((r) => {
      if (r.ok) { const copy = r.clone(); caches.open(CACHE).then((c) => c.put(e.request, copy)); }
      return r;
    }).catch(() => caches.match(e.request, { ignoreSearch: true })));
  } else {
    e.respondWith(caches.match(e.request).then((hit) => hit || fetch(e.request).then((r) => {
      if (r.ok) { const copy = r.clone(); caches.open(CACHE).then((c) => c.put(e.request, copy)); }
      return r;
    })));
  }
});
