# PDF pages on screen (M2-T4)

Date: 2026-11-28

- **Done:** `editor` and `library` may now use `pdf` (AGENTS.md section 3, root module map, addendum in decision
  0012). `ink` has a `PdfSource` interface; tiles and thumbnails draw the PDF page first (clipped to the page) and
  then pictures, ink and text, or paper and a "PDF missing" note when the PDF cannot be drawn. The editor's
  `NotebookPdfs` opens each PDF once per open notebook (`OpenOnceCache`, a failed PDF is not retried) and closes them
  when the editor closes; `PdfDocument.close()` now returns at once and closes on the PDF thread. The app creates one
  `PdfiumEngine` in `AppContainer`. Thumbnail cache keys include the PDF page. Tests: `OpenOnceCacheTest`,
  `PdfPainterTest` (plain JUnit, no Robolectric added to `ink` or `editor`).
- **Half done:** no screenshot of a PDF page: tiles need the native ink renderer, which Robolectric cannot load.
  To check on a device once M2-T5 can import a PDF.
- **Next:** see "Next step" above.
