# PDF engine proposal

Date: 2026-11-27

- **Done:** decision 0012 (proposed). The framework `PdfRenderer` has no outline API, no text before Android 12
  (31+ with SDK extension 13, otherwise 35) and cannot copy pages into a new PDF. Bundled PDFium
  (pdfium-binaries, own JNI) does all of it for about 3.5 MB more APK (arm64 only). Facts from the SDK's
  `api-versions.xml` and the PDFium release metadata.
- **Half done:** M2-T1 waits for the owner's OK (APK size, NDK and CMake).
- **Next:** see "Next step" above.
