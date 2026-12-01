# Import a PDF as a new notebook (M2-T5)

Date: 2026-11-28

- **Done:** library New → Import PDF opens the system picker (no storage permission). `PdfImporter` (library)
  copies the file unchanged into a new package, opens it once for page sizes, draws the first page as a cover PNG
  and lists the notebook (`NotebookRepository.createImported`); the editor then opens it. Damaged, unreadable and
  unsupported files show a short message and leave nothing behind (`discardImport`); protected PDFs show a password
  prompt (`PasswordDialog` in `design`) with a wrong-password line. Passwords live only in memory (`PdfPasswords`
  in `pdf`, one per app); the editor asks again in a later session (`EditorController.lockedPdf`). Library covers
  show the picture (`NotebookMeta.coverImage`, field 13; `CoverImages` decodes off the main thread with an LRU
  cache). Thumbnails drawn without their PDF are not cached on disk. Decision 0013 addendum. Fixed the dialog width
  cap (confirm, rename, message and password dialogs were full width on tablets).
- **Tests:** `PdfImporterTest` (12 cases, fake engine), `ImportedNotebookTest`, `PdfPasswordsTest`, cache
  `replace` cases in `OpenOnceCacheTest`, cover field round trip; screenshots `library-pdf.png` and
  `pdf-password.png`.
- **Half done:** not tried on a device (no PDFium on the JVM). The import note ("Importing PDF…") has no
  screenshot.
- **Next:** see "Next step" above.
