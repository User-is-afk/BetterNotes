# PDF links and outline (M2-T8)

Date: 2026-11-28

- **Done:** the JNI layer reads link areas (page jumps and web addresses) and the outline; `PdfDocument.links` and
  `outline`. The editor follows links on a finger tap while the pen draws, or any tap in read-only mode: page
  links jump to the notebook page showing that PDF page (`PdfNavigation`), web links ask "Open link?" first
  (http, https, mailto only). The pages panel has a Pages / Outline switch when a PDF has an outline. The import
  dialog has "Keep links and outline" (`PdfBackground.linksOff`, field 3, additive). Decision 0013 addendum.
- **Fixed on the way:** release builds packaged native libraries unstripped because the app module named no NDK;
  `libbnpdf.so` would have been 2.6 MB. The NDK version is now in `gradle/libs.versions.toml` (APK 11.4 MB).
- **Tests:** `PdfiumEngineTest` (links and outline with the fake PDFium), `PdfNavigationTest` (plain JUnit),
  `PdfPageTest` (flag round trip and old bytes), importer and choices cases, device test with a links fixture;
  screenshots `pages-outline.png` (new) and the three import dialog images (switch row).
- **Half done:** not tried on a device. Taps on links have no unit test (the ink canvas is not tested on the JVM).
- **Next:** see "Next step" above.
