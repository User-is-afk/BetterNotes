# 0003 — UI structure and the ink canvas

- **Date:** 2026-11-27
- **Status:** accepted

## Context

The first screens and the page canvas had to be built without a device. The choices below keep the code small,
fast to start and testable on the JVM.

## Decision

- **Live ink:** androidx.ink `InProgressStrokesView` draws the stroke being written. It renders on a
  front-buffered GL layer (androidx.graphics low latency), so we do not write our own GL code. Input is unbuffered
  (`requestUnbufferedDispatch`) and androidx.input `MotionEventPredictor` adds the predicted tail.
- **Committed ink:** `PageLayerView` renders paper, pattern and finished strokes into one viewport-sized bitmap
  and blits it every frame. New or erased strokes re-render only the area they touch; pan and zoom draw the old
  bitmap transformed and re-render when the gesture ends. **Replaced by 256 px background tiles in M1-T10,
  see decision 0006.**
- **Who owns page content:** the editor (`EditorController`). The canvas reports what the user did
  (`InkCanvasView.Listener`), the controller applies it to `PageContent` in memory, redraws, records undo and queues
  the page-log record on one channel, so records reach disk in order. The canvas never writes.
- **Screens:** plain state in `BetterNotesRoot` (library, editor, settings) instead of a navigation library;
  there are three screens and tabs must keep their order across them. Open tabs are saved with `rememberSaveable`.
- **State holders:** `EditorController` is a plain class remembered per notebook, not a ViewModel. The activity
  handles configuration changes itself (`android:configChanges`), so it is not recreated on rotation.
- **Dependencies:** repositories are created once in `AppContainer` (no DI framework). Dispatchers are passed in.
- **Tests:** screenshot tests live in the `app` module because it can see every screen. Test-only dependencies
  (`testImplementation`) are not part of the module graph rules; `app` tests may use `ink`.
- **Not yet built features** are shown as disabled toolbar buttons with the milestone in their description, so
  the layout matches the design and nothing pretends to work.

## Consequences

- Rendering many strokes after a zoom happens on the main thread until the tile cache lands (M1-T10).
- The editor cannot be screenshot-tested with the canvas in Robolectric (androidx.ink needs native code);
  only its toolbar and option rows are. The full editor is checked on a device (M1-T8).
