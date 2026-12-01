# ink/AGENTS.md — extra rules for the ink module

These rules add to the root `AGENTS.md`; they never replace it. Read the root file first.

The ink module owns the low-latency canvas, the tools that draw on it and the tile renderer.
It is the most speed-critical code in the app. Target: pen tip to visible ink ≤ 20 ms.

## Rules

- **No allocations on the draw path.** No `new`, no lambdas that capture, no boxing, no collection copies
  inside `onTouchEvent`, the render callback or anything they call. Reuse buffers and object pools.
  Verify with an allocation trace before marking a task done.
- **Front buffer for the live stroke only.** The stroke being drawn goes to the front buffer; finished strokes
  are committed to the multi-buffered layer and the tile cache.
- **Never block the render thread.** No disk, no locks held by other threads, no logging in hot loops.
- **No Compose and no storage dependencies.** `ink` depends only on `core-model`. Saving is the editor's job.
- **Batch touch history.** Use all historical points from each `MotionEvent`; use motion prediction for the
  predicted tail and discard it when real points arrive.
- **Tiles are 256 px.** Render tiles on a background thread; the canvas only composites ready tiles.
- **Every change to the draw path comes with a latency number** from the measurement method in `docs/decisions/`,
  recorded in the `docs/log/` entry of the change.
