# Open with and Share (M2-T7)

Date: 2026-11-28

- **Done:** `MainActivity` takes PDFs from "Open with" (VIEW) and "Share" (SEND), content URIs only, and is
  `singleTask`, so a file sent while the app is open reaches the running window (`onNewIntent`). `IncomingPdf`
  reads the file from the intent and ignores intents replayed from Recents; `PdfImportState.openFile` starts the
  root import flow without the picker once the library is loaded. No start animation when opened for a file.
  Decision 0013 addendum.
- **Tests:** `IncomingPdfTest` (Robolectric, 7 cases: VIEW, SEND, file URIs refused, Recents replay, and the merged
  manifest offering BetterNotes for PDFs only).
- **Half done:** not tried on a device.
- **Next:** see "Next step" above.
