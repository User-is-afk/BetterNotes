# 0005 — Page thumbnails: memory, a disk cache in the package, background rendering

- **Date:** 2026-11-27
- **Status:** accepted (M1-T9)

## Context

The pages panel showed only paper. It must show each page's ink without slowing the editor, and a 100-page
notebook must not render every page again each time it is opened.

## Decision

- **Rendering:** `ink/PageThumbnailRenderer` draws paper, pattern and strokes into a bitmap with
  `CanvasStrokeRenderer`, on one background lane (`limitedParallelism(1)` of the injected render dispatcher).
- **Memory:** `editor/PageThumbnails` keeps an LRU of 12 MB per open notebook. The editor removes a page's entry on
  every change to it.
- **Disk:** `notebooks/<id>/thumbs/<page id>_<key>.png`. The key is the page's look (width in pixels, template,
  paper color, size) plus a stamp of the page log (file size and modification time). Any write to the log changes
  the stamp, so an old picture is never shown for a changed page. Writing a picture deletes older ones of that
  page; deleting a page deletes its pictures.
- **The page being edited** is rendered from memory, not from disk, because its newest records may still be in the
  write queue. Disk thumbnails wait until the write queue is empty before reading the stamp.
- **This is a cache, not part of the notebook format.** It may be deleted at any time; nothing reads it except the
  pages panel. Backups (M3) leave `thumbs/` out.
- **PNG**, because lossy WebP needs API 30 and minSdk is 29. A phone thumbnail is about 17 KB.
- **Library covers stay as designed** (colored covers with the title). Showing the first page on a cover is not in
  the designs; if it is wanted later it can reuse this cache.

## Consequences

- No new library.
- The file stamp could in theory repeat after a compaction (same size, same millisecond). The cost would be one
  outdated picture until the next change; accepted.
