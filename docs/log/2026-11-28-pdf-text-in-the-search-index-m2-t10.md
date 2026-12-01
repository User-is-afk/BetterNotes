# PDF text in the search index (M2-T10)

Date: 2026-11-28

- **Code:** decision 0016. WorkManager queues local extraction after imported PDF pages are committed. It also
  picks up existing notebooks after load. Work opens PDFium on demand and yields between pages and during input.
  A versioned per-asset/page sidecar lets the search database (schema 3) rebuild without PDFium. PDF hits keep
  stable notebook page IDs. Encrypted PDFs are excluded from persistent text search. Image-only pages have no hit.
- **Tests:** repository coverage for re-imported pages, page moves, deletion during extraction, duplication, trash and
  rebuilding from the cache. The app test checks the input pause and that an unreadable PDF leaves later assets
  searchable. PDF engine unit tests cover encryption and native handle cleanup. The native fixture tests for rotated
  text, a blank page and encryption compiled. Device execution and latency measurements are pending.
- **Verification:** `./gradlew check :app:verifyRoborazziDebug assembleDebug assembleRelease :pdf:assembleDebugAndroidTest`
  passed. The merged release manifest has no WorkManager startup initializer or `INTERNET` permission.
