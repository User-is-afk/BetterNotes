# PDF engine (M2-T3)

Date: 2026-11-28

- **Done:** PDFium chromium/8138 from pdfium-binaries, downloaded by `:pdf:downloadPdfium_*` and checked by SHA-256,
  extracted into `pdf/build/pdfium/<abi>`. JNI in `pdf/src/main/cpp` (open with password, page count and sizes,
  open/close page, render a region into an ARGB_8888 bitmap filled white). Kotlin: `PdfEngine`, `PdfDocument`,
  `PdfException` with reasons, `PdfiumEngine` on one daemon thread, libraries loaded on first open, four pages kept
  open per document. Release APKs are arm64 only (debug adds x86_64): 11.1 MB, was 8.3 MB. libpdfium is 16 KB page
  aligned. CI installs NDK and CMake. JVM tests with a fake PDFium (9); device tests with PDFs written at test time
  (normal, rotated, RC4 password, damaged) build but have not run (no device seen).
- **Next:** see "Next step" above.
