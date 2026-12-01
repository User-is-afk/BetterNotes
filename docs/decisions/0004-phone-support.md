# 0004 — Phones are supported with a compact layout

- **Date:** 2026-11-27
- **Status:** accepted (replaces "phone layout not in scope" in AGENTS.md section 1)

## Context

The owner currently has only a phone to test on and asked for the app to be phone compatible.
The designs are drawn for a 1280 × 800 tablet only.

## Decision

- Tablet stays first. Phones get a **compact version** of the same layout, not a separate design.
- "Compact" means window width below 600 dp. `isCompact()` in the `design` module answers it; it is provided by
  `BnTheme`, so screens, dialogs and popups read the same value. It also applies to tablets in narrow split screen.
- What changes when compact:
  - Library: the sidebar becomes a section menu on the title; smaller covers, two or more columns.
  - Editor: a short toolbar (pages, lasso, pen, highlighter, eraser, laser, add page, more); tools of later
    milestones are left out instead of shown disabled; option rows scroll sideways; the pages panel is narrower.
  - Settings: the section list first, then the chosen page with a back button.
  - Dialogs fill the width (new notebook dialog becomes one scrolling column); the start animation text scales.
- Tokens, components and behaviour are the same on both. Speed targets are still measured on the reference tablet.

## Consequences

- Every screen needs a screenshot test at phone size too (`ScreenshotTest`, phone qualifiers 411 × 891 dp).
- New screens must be checked at both sizes before they are done.
