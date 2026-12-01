# Search integration into `main`

Date: 2026-12-01

- The integration contains PDF text indexing, library search, notebook search, and the desktop handwriting
  evaluation. The evaluator stays in `tools/handwriting/` and test sources. Model weights and sample files are
  local evaluation inputs.
- The combined build can be used for the pending tablet pass. Start with the native PDFium tests and verify
  embedded-text indexing after import and restart. Then verify search navigation, highlight alignment, and
  editor latency. M2-T10 and M2-T12 remain `needs device`. M2-T15 and handwriting engine selection remain open.
