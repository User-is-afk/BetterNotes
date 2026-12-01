# Verification of the stacked search branches

Date: 2026-12-01

- Tested each branch tip in order in a separate checkout: `codex/pdf-text-search` (`fc97b25`),
  `codex/library-search` (`1f14022`), `codex/notebook-search` (`3050a21`), and
  `codex/handwriting-decision` (`e9796bc`). Debug build, unit tests, `check`, screenshot verification and
  release build passed at every tip. The release APKs were 11.62, 11.65, 11.69 and 11.69 MB, respectively.
- The PDFium instrumentation APK built on the PDF-text and notebook-search tips. The handwriting tip also
  passed six Python tests and both explicit replay tests, rendering 61 fixtures. GitHub CI runs on pull
  requests and `main`. There were no open PRs at the time of the check.
- Next device pass starts with M2-T10, followed by library search navigation and timing (M2-T11 and
  M2-T15), M2-T12 highlights and gestures, and the M2-T13d handwriting sample collection. The tablet
  timings and native test runtime are still unverified.
