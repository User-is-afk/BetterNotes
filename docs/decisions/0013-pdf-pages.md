# 0013 — PDF pages: an optional PDF background in `PageMeta`

- **Date:** 2026-11-27
- **Status:** accepted (M2-T2). Changes the notebook file format (additive).

## Context

Imported PDF pages (M2-T5) are notebook pages with a PDF page drawn under the ink. The original PDF is never
changed (`AGENTS.md` section 3) and should be stored once, even when its pages are spread over several notebooks
or imported twice. Pages render as tiles on demand (decision 0006), so a page must say which PDF page it shows
without the PDF being opened to lay out the notebook.

## Decision

- **`PageMeta` gains `6 pdf`**, an optional message `PdfBackground { 1 asset, 2 pageIndex }`:
  - `asset` is the asset name of the unchanged PDF in `assets/`, `<sha-256>.pdf`, imported with
    `NotebookStore.importAsset` (decision 0008). The same file is stored once per notebook; duplicating a notebook
    copies it like pictures.
  - `pageIndex` is the page in that PDF, counted from 0.
- **The page box is the PDF page.** PDF points and our page units are the same (1/72 inch), so the page's
  `width` and `height` are set at import to the PDF page's size as shown (crop box, with its `/Rotate` applied).
  The renderer maps the PDF page onto the page box; nothing else about the PDF is copied into `notebook.pb`.
- **PDF pages use `template = BLANK` and `paperColor = WHITE`.** White is drawn first, so PDFs with transparent
  backgrounds look as they do in other viewers. Changing the paper template of a PDF page is not offered.
- **A missing or damaged PDF never hides the page.** The page shows white paper with a short "PDF missing" note,
  and its ink, text and pictures stay usable and exportable.
- **Passwords are not stored** anywhere: the user is asked once per app session when a protected PDF is opened.
- `formatVersion` stays 1: the change is additive and an absent field means a normal paper page.

## Not chosen

- **A shared library-wide PDF store** (one copy for all notebooks): saves space when one PDF is imported into
  several notebooks, but breaks the rule that a notebook package is complete on its own (`.bnote` export, backups,
  duplicating, deleting).
- **One page log record for the background:** the background is fixed page layout like the template, not an
  editable object, and the library and thumbnails need it without replaying the log.

## Migration

None needed: `pdf` is optional, so every existing page is a paper page and encodes to the same bytes as before
(golden-byte test). An older app version would show such pages as blank paper and could drop the field if it
rewrote `notebook.pb`; downgrades are not supported.

## Addendum (M2-T5, 2026-11-28): import, cover picture, passwords

- **`NotebookMeta` gains `13 coverImage`**, the asset name of a picture shown on the library cover instead of the
  cover color; `""` (absent) means the color as before. A PDF import stores its first page as a 320 px wide PNG
  asset. The field is generic so custom cover pictures can use it later. Additive, no migration: absent means "no
  picture", and notebooks without one encode to the same bytes as before (golden-byte test).
- **Import order:** the picked file is copied byte for byte into a new package's `assets/` (the notebook id is chosen
  first), then opened once to read the page sizes and draw the cover. Only then is `notebook.pb` written. A damaged
  file, an unreadable file or a cancelled password prompt deletes the package again
  (`NotebookRepository.discardImport`, which refuses listed notebooks), so nothing half-imported is ever listed. If
  the process dies while the password prompt is open, a package without `notebook.pb` stays behind; it is never
  listed and only takes space.
- **Passwords stay out of storage, as decided above.** `PdfPasswords` keeps them in memory, keyed by the asset name
  (the SHA-256 of the PDF's bytes), for the app process only. The password typed at import therefore also opens the
  notebook right after. In a later app session the editor asks once when it first needs a protected PDF; cancelling
  shows the pages as "PDF missing" until the notebook is opened again.
- **Page pictures drawn without their PDF** (locked or missing) are not written to the thumbnail disk cache, so a
  "PDF missing" picture never outlives the password prompt.
- A PDF page whose size PDFium cannot read gets A4 size instead of being dropped. A PDF with no pages counts as
  damaged.

## Addendum (M2-T6, 2026-11-28): import dialog

- The picked PDF is opened from its **staging package** (the package created for the copy, without
  `notebook.pb`) while the import dialog shows. "New notebook" turns that package into the notebook; "Add to
  notebook" copies the PDF into the chosen notebook's `assets/` (stored once, by hash) and removes the staging
  package; Cancel removes it. Pages are added in PDF order, whatever order they were tapped in.
- The import flow lives at the app root (`rememberPdfImport` in `library`, hosted by `BetterNotesRoot`), because the
  editor may not depend on `library` (AGENTS.md section 3). The library and the editor's Add page menu only start
  it with a target.

## Addendum (M2-T7, 2026-11-28): Open with and Share

- `MainActivity` takes `application/pdf` from VIEW ("Open with") and SEND ("Share") and is now
  `launchMode="singleTask"`: a file sent while BetterNotes is open reaches the running window through
  `onNewIntent`, instead of a second copy of the app starting inside the sender's task with its own tabs.
- Only `content://` URIs are accepted. A `file://` URI could point into our own private storage, and reading other
  apps' files by path needs a storage permission we do not ask for. Intents replayed from Recents
  (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`) and the launch intent after a restore are ignored, so a file is never
  imported twice.
- The file goes through the same root import flow as the picker (`PdfImportState.openFile`), as soon as the library
  is loaded and no other import is running. It is copied at once, while the sender's read grant is valid. The dialog
  starts as "New notebook"; the user can switch to "Add to notebook". The start animation does not play when the app
  was opened for a file.

## Addendum (M2-T8, 2026-11-28): links and outline

- **Format (additive):** `PdfBackground.linksOff` (field 3) is true when "Keep links and outline" was off at import.
  It is written only when true, so pages from before M2-T8 decode unchanged and keep their links (tested).
- **Engine:** the JNI layer reads link annotations (`FPDFLink_*`, GoTo destinations and URI actions only; launch,
  remote GoTo and JavaScript actions are left out) and the outline (`FPDFBookmark_*`, capped at 2,000 entries and
  16 levels because damaged outlines can loop). Link areas come back in points as shown, like rendering.
- **Which taps follow links:** a finger tap while the pen draws (finger set to pan, or after a stylus was seen),
  and any tap in read-only mode. Pen taps keep drawing dots; Text and Image tool taps keep their meaning. On a
  phone where the finger draws, links therefore work in read-only mode.
- **Page links** jump to the notebook page that shows the target PDF page, the nearest copy when the PDF was added
  more than once; a target left out at import does nothing. **Web links** open outside the app, only after an
  "Open link?" prompt, and only `http`, `https` and `mailto` (plus `www.` addresses, read as `https`); `javascript:`,
  `file:`, `intent:` and `content:` never open.
- **Outline:** the pages panel gets a Pages / Outline switch when a PDF in the notebook has an outline. One section
  per PDF, in page order; entries whose page was left out are dimmed. An asset's outline is cached for the open
  notebook, since an asset is named by its content.
  On phones the panel is too narrow: it shows an "Outline" button, and the outline opens as a full-width sheet over
  the editor (choosing an entry or Back closes it), so the page is never squeezed.
- **Native libraries are now stripped in release.** The app module did not name the NDK, so AGP packaged every
  native library unstripped; `libbnpdf.so` with the C++ standard library grew to 2.6 MB that way. The NDK version
  now lives in `gradle/libs.versions.toml` and both `pdf` and `app` use it (stripped: 289 KB).
