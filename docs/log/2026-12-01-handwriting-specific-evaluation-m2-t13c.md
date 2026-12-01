# Handwriting-specific evaluation (M2-T13c)

Date: 2026-12-01

- **Measured:** DE·HTR v2 and Inria both recovered 40 of 72 German tablet-stroke prefixes. Paddle Small led on
  the 24 genuine English stylus lines at 53 of 74. Decision 0015 records the comparison and sample limitations.
  The results keep production integration pending. The next step uses purpose-written BetterNotes pages.
- **Checks:** six Python unit tests, opt-in replay of 61 trajectory lines, `check`, `:app:verifyRoborazziDebug`
  and `assembleRelease` passed. The unsigned arm64 APK is 11.69 MB. Tablet checks are pending.
