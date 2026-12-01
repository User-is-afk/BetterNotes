# 0011 — Library index: Room as a rebuildable cache of `notebook.pb` files

- **Date:** 2026-11-27
- **Status:** accepted (M1-T15). Adds two libraries: Room 2.8.5 (`androidx.room`) and the KSP 2.3.14 Gradle
  plugin (`com.google.devtools.ksp`), which generates Room's code at build time. No change to the notebook files.

## Context

Until now `NotebookRepository.load()` listed `notebooks/` and opened every `notebook.pb`. With 2,000 notebooks
that is 2,000 file opens before the library can show anything, against a 600 ms cold start budget
(`AGENTS.md` section 2). `AGENTS.md` section 3 already names SQLite via Room for the index and requires that the
index can always be rebuilt from the notebook packages. Full-text search (M2) will need the same database.

## Decision

- **One table, `notebooks`**, in `library-index.db` in the app's normal database folder (not inside `library/`,
  so backups of the library never contain it). One row per notebook:
  `id`, `title`, `folder_id`, `modified_at_millis`, `trashed_at_millis`, `favorite` (for later queries and
  search), `stamp` and `meta` (the encoded `NotebookMeta`, exactly the bytes of `notebook.pb`).
- **The files stay the truth.** Every write first saves `notebook.pb`, then the row. The **stamp** is the meta
  file's length and modified time; a row whose stamp no longer matches the file is stale.
- **Start-up:**
  1. Read all `meta` blobs in one query and show the library from them.
  2. Then, in the serial write lane, compare stamps: list `notebooks/` and look at each `notebook.pb`'s length
     and time (no file is opened). Changed or new packages are read and indexed, rows of missing packages are
     removed. This repairs a crash between the file and the row, a backup restore, or files copied in by hand.
  3. If the index is empty, cannot be opened or cannot be read, the library is read from the files as before and
     the index is rebuilt in one transaction.
- **The index can never lose data.** Write errors are ignored (the next start repairs the row). Rows that do not
  decode are skipped and re-read from their file. Schema changes drop the tables and rebuild
  (`fallbackToDestructiveMigration`), so there are no index migrations and no exported schemas.
- **Folders stay in `folders.pb`** (decision 0010). It is one small file, read directly; the index only has a
  `folder_id` column.
- **Only the repository touches the index**, behind the small `LibraryIndex` interface, so unit tests run with an
  in-memory fake and Room stays inside `core-storage`.
- All list changes (`notebooks` state) and index writes happen in the same serial lane as file writes, so the
  stamp check can never race a create, duplicate or delete.

## Not chosen

- **Plain `SQLiteOpenHelper`:** no new library, but `AGENTS.md` already chose Room, and search (M2) will want its
  queries, transactions and generated code.
- **One summary file for the whole library:** fast to read, but a second copy of the truth that would need its own
  crash-safe format and repair logic; Room gives transactions for free.
- **Bundled SQLite driver** (`androidx.sqlite:sqlite-bundled`, needed for FTS5 on every device): about 1 MB per
  ABI. Decided in M2 when search is built; the framework SQLite is enough for this table.

## Measuring

The start budget is checked on the reference tablet with the macrobenchmarks (M0-T9). A Robolectric test loads
2,000 notebooks through the real Room index to prove it works at that size.
