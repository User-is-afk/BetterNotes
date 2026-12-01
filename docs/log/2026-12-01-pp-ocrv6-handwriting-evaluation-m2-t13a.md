# PP-OCRv6 handwriting evaluation (M2-T13a)

Date: 2026-12-01

- **Measured:** both releases ran locally on 136 examples. Small reduced character errors in all four sets, but
  recovered only 29 of 72 prefixes on the German tablet trajectories and 70 of 162 on English photo crops.
  The complete comparison and input limitations are in decision 0015. The 37 trajectory lines were rasterized
  after writing and reading BetterNotes page logs. No recognizer was added to the app.
- **Checks:** baseline `assembleDebug test`, the page-log renderer test and the three desktop evaluator unit tests
  passed. `check`, `:app:verifyRoborazziDebug` and `assembleRelease` passed. The arm64 APK remains 11.69 MB.
  The desktop command and public data sources are in `tools/handwriting/README.md`.
