# 0009 — Recognized shapes are stored as ordinary ink strokes (for now)

- **Date:** 2026-11-27
- **Status:** accepted (M1-T13). No file format change.

## Context

M1-T13 adds the Shapes tool and "hold to straighten": the user draws a rough line, triangle, rectangle or
ellipse and it becomes a clean one. The plan (`docs/PLAN.md`) also wants shapes that "stay editable" with fill,
line style and a shape context menu. That needs a new record kind, handles and a menu, which is far more than
one task.

## Decision

- **A recognized shape is written as a normal `StrokeRecord`** with the pen's brush, color and size. Its points are
  generated from the clean shape (one point about every 2 page units, corners repeated so the brush keeps them
  sharp, steady timestamps, one constant pressure taken from the drawn stroke). Everything that works for ink
  works for shapes at once: tiles, thumbnails, undo, lasso, move, color, eraser, export later.
- **Recognition lives in `core-model` (`ShapeRecognizer`)**, pure Kotlin with unit tests. It knows: straight line
  (snapped to horizontal or vertical within 4°), triangle, quadrilateral (snapped to an axis-aligned rectangle when
  all sides are within 10° of the axes) and ellipse (a circle when both radii are within 12%). Anything else is
  not recognized and the stroke stays as drawn.
- **Hold to straighten:** with the pen or highlighter, keeping the pen still (within 6 dp) for 0.5 s at the end of a
  stroke replaces it with the recognized shape, with a short haptic tick. The rest of that touch is ignored.
- **Shapes tool:** draws with the pen's style; every stroke is recognized when it ends. Strokes that are no shape
  stay as drawn, so nothing the user wrote is lost. Tapping the selected tool again opens the pen options.
- Recognition runs on the main thread when the pen holds still or lifts, never per input sample. It is a few
  hundred points through Ramer–Douglas–Peucker and a radius check: well under a millisecond.

## Later

A real shape record (`Shape` message in the page log, editable corners, fill, line style, the shape menu from the
plan) comes with its own decision file and migration. Strokes written as shapes until then stay ink.
