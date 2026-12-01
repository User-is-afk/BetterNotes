# 0007 — Text boxes are a second record kind in the page log

- **Date:** 2026-11-27
- **Status:** accepted (M1-T11). Changes the notebook file format (additive).

## Context

The Text tool places typed text on a page. It must be saved like ink (every change on disk within a second,
crash-safe, undoable) and drawn by the same tile renderer, thumbnails and later PDF export.

## Decision

- **New message `TextBox`** (all fields have fixed proto numbers):
  `1 id`, `2 x`, `3 y`, `4 width`, `5 height`, `6 text`, `7 color (fixed32 ARGB)`, `8 fontSize`.
  Position, width, height and font size are in page units (1/72 inch, like strokes). `x, y` is the top-left
  corner. `height` is measured when the box is saved, so hit testing and redraw areas need no text layout.
- **`PageLogEntry` gains two fields:** `4 addedTexts` (repeated TextBox) and `5 removedTextIds` (packed int64).
  A changed box is written as "remove old id, add new box with the same id", exactly like a moved stroke.
- **Ids** come from the same per-page counter as stroke ids, so an id is unique on a page across both kinds.
- **Undo** works on the same `PageChange`, which now carries strokes and text boxes.
- **Drawing:** `ink/TextPainter` lays text out with `StaticLayout` in page units; tiles, thumbnails and the editor's
  measuring use it, so the saved height matches what is drawn. While a box is being edited it is hidden from the
  tiles and shown as a Compose text field at the same place and scale.
- **Not in scope now:** selecting text boxes with the lasso, rich text (bold, lists), fonts other than the app
  font. Text is not erased by the eraser (as in other note apps); it is deleted from the text box itself.

## Migration

None needed: the new fields are optional and empty by default. Old logs decode unchanged, and an entry without
text boxes encodes to exactly the same bytes as before. `ProtoCodecTest` checks both against bytes captured
from the previous version.

Older app versions would ignore the new fields and not show text boxes; there are no released versions yet.
