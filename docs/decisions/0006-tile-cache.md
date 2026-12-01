# 0006 — The committed page is drawn from 256 px tiles rendered in the background

- **Date:** 2026-11-27
- **Status:** accepted (M1-T10, replaces the viewport bitmap of decision 0003)

## Context

`PageLayerView` rendered the whole visible page into one viewport-sized bitmap on the main thread: after every
pan or zoom, on every page flip, and for each changed area. On the phone half of all frames missed their deadline
while flipping pages and writing (debug build). `ink/AGENTS.md` asks for 256 px tiles rendered on a background
thread, with the canvas only compositing ready tiles.

## Decision

- **Levels.** A zoom level is the scale the view settled at. Its tile grid covers the page at that scale
  (`TileGrid`, a flat array per level; at 6× zoom a page has under 1,000 tiles, so no map and no boxing).
- **Frames** draw: canvas color, page shadow, a plain paper rectangle, then the ready tiles of the old level (if
  any) and of the current level, then the overlay, selection, lasso and laser. A frame never waits for a tile;
  a missing tile shows blank paper for a few milliseconds.
- **Pinch:** the current level is drawn stretched. When the pinch ends, a new level starts and the old one stays
  underneath until the new tiles cover the screen. Panning at the same zoom reuses tiles and only asks for the
  newly visible ones.
- **Rendering:** two shared daemon threads (`TileWorkers`), each with its own `CanvasStrokeRenderer`. Jobs carry
  an immutable snapshot of the strokes taken on the main thread. Every change bumps a version; a tile keeps the
  newest version it shows, so late or out-of-order results are ignored.
- **Changes** re-render only the visible tiles they touch and drop the hidden ones. New strokes are drawn directly
  on top (the overlay) until every tile under them shows their version, so a finished stroke never disappears for
  a frame. Erased strokes stay visible until their tiles arrive (a few milliseconds).
- **Built meshes** are shared with the workers in a concurrent map keyed by stroke id and checked by identity,
  because moving or recoloring keeps the id.
- **Bitmaps are not pooled.** A pooled bitmap could be rewritten while the render thread still draws the previous
  frame from it; each job allocates on its worker thread instead.
- **Memory:** a level keeps about two screens of tiles (256 KB each); tiles far from the screen are dropped.

## Measured (Galaxy A56 phone, debug build, flip back and forth 3×, then 4 strokes; 3 runs each)

| | Janky frames | 50th percentile | 90th percentile |
| --- | --- | --- | --- |
| Viewport bitmap (before) | 48–50 % | 18–19 ms | 48 ms |
| Tiles (after) | 19–27 % | 13 ms | 20–24 ms |

The remaining slow frames are on the UI thread during the page flip (Compose, debug build). The live stroke path
(front buffer) did not change; pen-to-pixel latency still needs M0-T6 on the reference tablet.

## Consequences

- No new library.
- A tile that fails to render (renderer exception) logs a warning and shows plain paper instead of crashing.
