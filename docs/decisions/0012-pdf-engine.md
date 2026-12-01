# 0012 — PDF engine: bundled PDFium with a small JNI layer (arm64 only)

- **Date:** 2026-11-27
- **Status:** accepted (M2-T1), approved by the owner on 2026-11-27. Adds a native library of about 3.5 MB to the
  APK (about 7 MB once installed) and needs the Android NDK (29.0.14206865) and CMake (4.1.2) on every build
  machine.

## Context

M2 needs, from one PDF engine (`docs/PLAN.md`, "PDF import and export"):

1. Render any region of a page at any scale, off the main thread (tile cache, decision 0006).
2. Text with positions on every supported Android version (minSdk 29): search (M2-T10) and hit highlighting.
3. Links and the outline (M2-T8, import option "Keep PDF links and outline", on by default).
4. Password-protected PDFs, asked once, never stored.
5. Export that **reuses the original PDF page** and adds ink as vectors (M2-T17), from several PDFs and blank
   pages in one file, in any order; optional editable ink annotations (M2-T20).
6. Small APK (under 25 MB, today about 8.3 MB) and loading on first use only (`AGENTS.md` section 2).

## Options

Facts on the framework come from `api-versions.xml` of the installed SDK (platform 37); PDFium sizes from the
`bblanchon/pdfium-binaries` release `chromium/8138` (2026-11-04).

| Need | A. Framework `PdfRenderer` + `PdfDocument` | B. Bundled PDFium + own JNI |
| --- | --- | --- |
| 1. Render regions | Yes, API 21+ (one open page per renderer at a time) | Yes, all versions (PDFium is not thread-safe: one PDF thread) |
| 2. Text with positions | API 35, or API 31–34 with SDK extension 13 (`PdfRendererPreV`). **None on Android 10 and 11** | Yes, all versions |
| 3. Links / outline | Links API 35 (31+ with ext 13). **No outline API at all** | Both, all versions |
| 4. Password | API 35 (`LoadParams`); older versions throw | Yes, all versions |
| 5. Export reusing original pages | **No.** `PdfRenderer.write` can only save the same document (page objects from API 36.1); pages cannot be copied, merged or reordered. PDF pages would be rendered into the export as 300 dpi pictures: big files, no selectable text | Yes: `FPDF_ImportPages` into a new document, ink as path objects, ink annotations, save |
| 6. APK size | 0 MB | arm64 release archive (library plus headers) is 3.5 MB compressed; the library adds about 3.5 MB to the APK and about 7 MB unpacked (estimates, measured in M2-T3) |
| Build | Nothing new | NDK and CMake (local machines and CI); a small C++ JNI file in `pdf` |
| Tests | Real rendering only on a device | Real rendering only on a device |

Also looked at: `io.legere:pdfiumandroid` (a ready PDFium wrapper, no NDK needed). Its latest version is an alpha
(3.0.4-alpha01) and it covers viewing (render, text, links, outline) but not building a new PDF from imported
pages, so export would still need our own JNI. A pure-Kotlin PDF writer was not considered: parsing arbitrary PDFs
is exactly what PDFium is for.

## Decision: B

- **PDFium** from the prebuilt `pdfium-binaries` (BSD-3-Clause and Apache 2.0, listed in the app's licenses),
  without V8/XFA (no JavaScript in PDFs). A release at least two weeks old, pinned by version and SHA-256 in a
  Gradle task that downloads it into the build folder (nothing binary committed).
- **Our own JNI layer** in `pdf/src/main/cpp`, only the calls we use: open (with password), page count and sizes,
  render a region into an Android `Bitmap`, text with boxes, links, outline, import pages, add path objects and
  ink annotations, save. Kotlin API in `pdf` hides every PDFium type; other modules never see JNI.
- **Loaded on first use:** `System.loadLibrary("pdfium")` runs the first time a PDF is opened, on the PDF thread.
  Cold start never touches it.
- **One PDF thread:** PDFium is not thread-safe, so every call goes through one dispatcher in `pdf`. The tile
  cache sends PDF tiles there; ink tiles keep their two threads.
- **ABIs:** release builds ship **arm64-v8a only** (every tablet and phone we target since about 2019; the Galaxy
  A56 and Tab S9 FE are arm64). Debug builds add x86_64 for the emulator. 32-bit ARM can be added later for about
  3 MB more if someone needs it.
- **Tests:** page mapping, export layout and everything around the engine are plain Kotlin with JVM tests and a
  fake engine. The JNI layer gets instrumented tests (`pdf/src/androidTest`) with small fixture PDFs, run on the
  phone now and in CI once an emulator job exists (M0-T9).
- **Framework `PdfDocument`** is not needed: the export writes through PDFium too, so ink is vectors on both new
  and PDF pages.

## What A would have meant (not chosen)

Rendering, import and display work everywhere. Search in PDF text and links work only on Android 12+ with the
system update (most devices). The outline (M2-T8, half of it), export of PDF pages as originals (M2-T17 falls back
to pictures) and editable annotations on older versions (M2-T20) would be dropped or reduced.

## Addendum (M2-T4, 2026-11-28): who may use `pdf`

`editor` and `library` may depend on `pdf` (`AGENTS.md` section 3 and the module map in the root
`build.gradle.kts`). The editor draws PDF pages, imports pages into a notebook and exports; the library imports
PDFs as new notebooks. Both use only the `PdfEngine` interface; the app creates the one `PdfiumEngine` and passes it
in, and the native library still loads only when the first PDF is opened. `ink` still never sees PDFs: it asks a
`PdfSource` interface the editor implements, like `ImageSource` for pictures.
