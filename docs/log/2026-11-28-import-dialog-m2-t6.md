# Import dialog (M2-T6)

Date: 2026-11-28

- **Done:** the import dialog as in the ImportPDF artboard (`ImportPdfDialog`, two panes on tablets, one column on
  phones): file card, Import as New notebook or Add to notebook, title and cover (first page or a color) or target
  notebook and position (After page N, At start, At end), page thumbnails drawn on the PDF thread with tap to leave
  out, a range field ("1–3, 7", `PageRanges`) and Select all. `PdfImporter` now works in two steps (`open`, then
  `createNotebook` or `addToNotebook` or `discard`); `ImportChoices` holds the dialog state. The flow moved to the
  app root (`rememberPdfImport`, `PdfImportDialogs`) so the editor's Add page menu has "Insert PDF pages"; after
  adding, the editor jumps to the first new page. `Segmented` can fill the width. Titles turn underscores into
  spaces. Decision 0013 addendum.
- **Tests:** `PdfImporterTest` (18 cases), `ImportChoicesTest`, `PageRangesTest`; screenshots `import-pdf.png`,
  `import-pdf-add.png`, `phone-import-pdf.png` (with a fake PDF, `FakePdf` in app tests).
- **Half done:** the artboard's three switches wait for their tasks (see TASKS). Not tried on a device.
- **Next:** see "Next step" above.
