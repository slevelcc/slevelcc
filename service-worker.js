const CACHE_NAME = "slevelcc-pwa-v3";
const APP_SHELL = [
  "./",
  "./index.html",
  "./manifest.webmanifest",
  "./assets/favicon.svg",
  "./assets/logo.svg",
  "./assets/icon-192.svg",
  "./assets/icon-512.svg"
];

self.addEventListener("install", event => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then(cache => cache.addAll(APP_SHELL))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", event => {
  event.waitUntil(
    caches.keys()
      .then(names => Promise.all(
        names.filter(name => name.startsWith("slevelcc-pwa-") && name !== CACHE_NAME)
          .map(name => caches.delete(name))
      ))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("message", event => {
  if (event.data?.type !== "CACHE_LESSONS" || !Array.isArray(event.data.urls)) return;

  const appPath = new URL("./", self.registration.scope).pathname;
  const lessonUrls = event.data.urls.filter(value => {
    try {
      const url = new URL(value);
      return url.origin === self.location.origin &&
        url.pathname.startsWith(appPath) &&
        url.pathname.endsWith(".html");
    } catch {
      return false;
    }
  });

  event.waitUntil(
    caches.open(CACHE_NAME).then(async cache => {
      const results = await Promise.allSettled(
        lessonUrls.map(async url => {
          const response = await fetch(url, { cache: "reload" });
          if (!response.ok) return false;
          await cache.put(url, response);
          return true;
        })
      );
      const cached = results.filter(result => result.status === "fulfilled" && result.value).length;
      event.ports[0]?.postMessage({
        type: "CACHE_LESSONS_RESULT",
        total: lessonUrls.length,
        cached,
        failed: lessonUrls.length - cached
      });
    })
  );
});

self.addEventListener("fetch", event => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;

  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request)
        .then(response => {
          if (response.ok) {
            const copy = response.clone();
            event.waitUntil(caches.open(CACHE_NAME).then(cache => cache.put(request, copy)));
          }
          return response;
        })
        .catch(async () => {
          const cached = await caches.match(request);
          if (cached) return cached;
          return new Response(
            "यह पेज अभी ऑफलाइन उपलब्ध नहीं है। इंटरनेट से जुड़कर इसे एक बार खोलें।",
            { status: 503, headers: { "Content-Type": "text/plain; charset=utf-8" } }
          );
        })
    );
    return;
  }

  event.respondWith(
    caches.match(request).then(cached => cached || fetch(request).then(response => {
      if (response.ok) {
        const copy = response.clone();
        event.waitUntil(caches.open(CACHE_NAME).then(cache => cache.put(request, copy)));
      }
      return response;
    }))
  );
});
