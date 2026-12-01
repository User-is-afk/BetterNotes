# Phone pass for the PDF work (M2-T3 to M2-T8)

Date: 2026-11-28

- **Device tests:** `./gradlew :pdf:connectedDebugAndroidTest` 6 of 6 on the Galaxy A56 (Android 16): open, sizes
  with rotation, whole page and tile, password, damaged and missing files, links and outline. The first run failed
  in the tile test only because the test expected red one pixel before the square starts; the test was fixed.
- **On the phone, passed:** New → Import PDF through the system picker; the import dialog with real thumbnails
  and the title from the file name; the editor opens on page 1 with the PDF sharp under the ink; landscape page;
  ink on a PDF page kept after force-stop; covers in the library. Links in read-only mode: all three contents links
  jump (also to the landscape page); the web link asks "Open link?", Cancel stays, Open starts Samsung Internet.
  Outline: entries jump. Importing with "Keep links and outline" off: no jumps, no prompt, no Outline button.
  Open with → BetterNotes from the file manager while open and while force-stopped: the import dialog opens
  in BetterNotes' own task (one task in `am stack list`), no start animation when closed. Reopening from Recents
  after the process was killed does not import again. Cancel leaves no notebook. Cold start 585 ms (debug).
- **Bugs found and fixed:**
  - **Ink went to the wrong notebook after switching tabs** (since M1). `EditorScreen` stayed in the same
    composition slot, made a new controller for the new notebook, but kept the canvas view attached to the old,
    closed one: the page showed "PDF missing" and strokes were saved into the previous notebook. Now the app shell
    keys the editor by notebook and the editor keys the canvas by controller. Checked on the phone with two tabs:
    each stroke lands in its own notebook's page log.
  - On phones the Pages / Outline switch was clipped in the 112 dp panel, and the 220 dp outline panel squeezed the
    page so the page counter covered undo/redo. Phones now show an "Outline" button in the panel and the outline as
    a full-width sheet over the editor (`OutlineSheet`; Back or choosing an entry closes it). Tablets unchanged.
    `EditorController.outlineOpen` holds the choice. Screenshot `phone-outline.png`.
- **Not tried:** Share, password prompt, damaged file, page picking and cover in the dialog, Insert PDF pages
  (the test session ended before these were reached).
- **Next:** see "Next step" above.
