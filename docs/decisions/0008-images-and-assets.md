# 0008 — Images: a third record kind in the page log, originals stored unchanged in the package

- **Date:** 2026-11-27
- **Status:** accepted (M1-T12). Changes the notebook file format (additive).

## Context

The Image tool inserts a picture from the system photo picker. `AGENTS.md` requires that the original of an
imported image is never modified, that saving is crash-safe, and that heavy work stays off the main thread.

## Decision

- **Assets:** the picked file is copied byte for byte to `notebooks/<id>/assets/<sha-256>.<ext>`. Copying goes to
  a temp file first and is renamed when complete, so a crash never leaves half a file under a real name. The hash
  name means the same picture inserted twice is stored once. The extension comes from the file's MIME type.
- **New message `ImageBox`:** `1 id`, `2 x`, `3 y`, `4 width`, `5 height`, `6 asset` (the file name in `assets/`).
  Page units, `x, y` is the top-left corner. Width and height keep the picture's aspect ratio (after EXIF
  rotation) unless a later version adds cropping.
- **`PageLogEntry` gains** `6 addedImages` (repeated ImageBox) and `7 removedImageIds` (packed int64). A moved or
  resized image is "remove old id, add new box with the same id", like strokes and text boxes. Ids share the
  per-page counter.
- **Decoding:** `android.graphics.ImageDecoder` (API 28+, minSdk is 29), which applies EXIF rotation, decodes
  straight to the size a tile needs (`setTargetSize`) and into software bitmaps (tiles draw on a software canvas).
  Decoding happens on the tile workers; decoded bitmaps are kept in a 32 MB LRU per open notebook, keyed by
  asset and a power-of-two width bucket, so zooming does not decode again for every tile.
- **Module rule:** `ink` does not read files. It asks an `ImageSource` (implemented by the editor) for a bitmap.
- **Duplicating a notebook copies `assets/`.** Deleting a notebook deletes it with the package.
- **Unused assets** (image deleted, undo no longer possible) stay in the package for now. Cleaning them when the
  log is compacted is a later task; nothing reads an asset no record points to.
- **Not in scope now:** cropping, rotating by hand, lasso selection of images, images from the camera or files
  other than the photo picker.

## Migration

None: the new fields are optional and empty by default. The byte-for-byte tests from decision 0007 cover old
entries and entries without images.

## Consequences

- No new library (`activity-compose` is already used; the editor module now uses it too for the photo picker).
