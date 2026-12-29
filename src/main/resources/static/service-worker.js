const SERVICE_WORKER_VERSION = "analitik-pwa-v2";

self.addEventListener("install", (event) => {
    console.info(`[Analitik] Installing ${SERVICE_WORKER_VERSION}`);

    // Activate the new service worker immediately.
    self.skipWaiting();
});

self.addEventListener("activate", (event) => {
    console.info(`[Analitik] Activated ${SERVICE_WORKER_VERSION}`);

    // Allow this service worker to control open pages.
    event.waitUntil(self.clients.claim());
});
