# Handwriting recognition decision (M2-T13)

Date: 2026-11-29

- **Decision:** German and English recognition runs on-device. The owner authorized explicitly requested model
  downloads in Settings. Google documents Digital Ink SDK analytics, so it conflicts with the no-telemetry rule.
  Decision 0015 records the AAR and model sizes and compares offline alternatives. No dependencies or runtime
  permissions were added.
- **Next:** M2-T13a compares the quality of PP-OCRv6 Tiny and Small on saved strokes before choosing an engine.
  The baseline `assembleDebug test` passed.
