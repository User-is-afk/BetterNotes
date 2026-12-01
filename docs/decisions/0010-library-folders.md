# 0010 — Library folders: `folders.pb` plus a folder id in each notebook

- **Date:** 2026-11-27
- **Status:** accepted (M1-T14). Changes the notebook file format (additive) and adds one library file.

## Context

The library needs folders (Goodnotes-style, nested) to sort notebooks. The index database planned in M1-T15
must stay rebuildable from files alone (`AGENTS.md` section 3), so folder membership cannot live only in the
database. Empty folders must survive too, and they have no notebook package to live in.

## Decision

- **`<root>/folders.pb`** holds every folder as `FolderList { 1 folders }` with
  `Folder { 1 id, 2 name, 3 parentId ("" = top level), 4 createdAtMillis }`. Written atomically (temp file and
  rename) like `notebook.pb`. Ids are random UUIDs, so renaming a folder touches only this file.
- **`NotebookMeta` gains `12 folderId`** (string, `""` = top level). Moving a notebook rewrites only its own
  `notebook.pb`; it does not change the modified time (it is not an edit of the notebook).
- **Nothing is ever hidden.** A notebook whose folder id is unknown (folder file lost, folder deleted while the
  notebook was in the trash, a notebook copied in from elsewhere) is shown at the top level. A folder whose
  parent is unknown is shown at the top level too, and a parent chain with a loop is cut where it repeats.
- **Deleting a folder** moves every notebook inside it (also in its subfolders) to the trash and removes the
  folders. The confirm dialog says how many notebooks that is. Restoring such a notebook puts it at the top level.
- **Library sections:** Documents shows the current folder (folders first, by name, then notebooks with the chosen
  sort). Favorites, Recent and Trash ignore folders. A new notebook is created in the folder that is open.
- **Not in scope now:** moving folders into other folders, folder colors, dragging notebooks onto folders.

## Migration

None needed: `folderId` is optional and empty by default, so every existing notebook is at the top level and
encodes to the same bytes as before (tested). A missing `folders.pb` means "no folders".
