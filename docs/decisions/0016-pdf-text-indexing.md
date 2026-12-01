# 0016 — Index PDF text with WorkManager

- **Date:** 2026-11-28
- **Status:** accepted for M2-T10. Decision 0015 is reserved for handwriting recognition.

## Decision

- The app queues an ordinary one-time WorkManager job after a notebook gains PDF pages, including imports and
  duplicates. Queued work survives process death. After the library loads, a background check also queues work for
  older notebooks or an interrupted import. WorkManager initializes on demand off the startup path. The job needs
  no network access or foreground service. WorkManager 2.12.0 adds about 0.20 MB to the arm64 release build along
  with the indexing code. [WorkManager initialization](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration)
- The worker waits for touch and keyboard input to settle before opening a PDF or reading a page. It yields between
  pages. PDFium calls run on the same serial thread as rendering. A call already in progress finishes before the
  next one can start. The text-only open reads the page count without walking every page to get its size.
  Extraction is capped at one million characters per page to bound the text passed through JNI and into search.
- A versioned, derived sidecar `pdf-text-v1/<asset>/<pdf page index>.txt` in the notebook package caches UTF-8
  text per source page. Files are written atomically. An empty file records a page with no searchable text. A cache
  file is reused when the same source page appears more than once or the library index is rebuilt. Existing notebook
  metadata and page logs need no migration. The original PDF stays byte-for-byte unchanged.
- `library-index.db` schema version 3 tracks PDF source stamps separately from typed text stamps. PDF hits store
  stable notebook page IDs, so the current page number comes from notebook metadata even after insertion or moves.
  A dropped database is rebuilt from the packages as in decision 0014.
- Encrypted PDFs are excluded from persistent text search, including PDFs with an empty user password. This keeps
  their plaintext out of both the sidecar and the search database. PDFium identifies encryption via the security
  handler. Passwords remain in memory for viewing. Scanned pages without embedded text produce no hit.
  [PDFium public API](https://pdfium.googlesource.com/pdfium/+/refs/heads/main/public/fpdfview.h)

## Alternatives

- An app-scoped coroutine alone would lose scheduled work when the app exits. WorkManager also supports the
  background work planned for later milestones.
- Putting extracted text in `notebook.pb` would make library loading and metadata updates carry the entire text of
  every imported PDF. A sidecar lets search rebuild without opening PDFium and keeps metadata small.
