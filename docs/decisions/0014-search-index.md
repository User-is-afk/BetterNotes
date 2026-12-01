# 0014 — Search index: FTS4 in the library index database

- **Date:** 2026-11-28
- **Status:** accepted (M2-T9). No new library; Room (decision 0011) already has FTS4 entities. No change to the
  notebook files.

## Context

M2 needs full-text search over titles, typed text, PDF text (M2-T10) and recognized handwriting (M2-T14), with
first results in 150 ms for 1,000 notebooks (`AGENTS.md` section 2). SQLite offers two full-text engines:

- **FTS4** is compiled into Android's own SQLite on every version we support (minSdk 29). Its `unicode61`
  tokenizer ignores case and folds accents and umlauts ("ubung" finds "Übung"), and `word*` matches prefixes
  ("Mathe" finds "Mathematik"). It has no built-in ranking function.
- **FTS5** ranks results (bm25) and is newer, but Android's SQLite is built without it ("no such module: fts5",
  checked on SQLite 3.44 under Robolectric; the framework builds leave it out too). Using it means shipping our own
  SQLite through `androidx.sqlite:sqlite-bundled`: about 1 MB of native code for arm64 alone, for every user, plus a
  second SQLite next to the system one.

## Decision

- **FTS4 with the `unicode61` tokenizer**, in the same `library-index.db` as the notebook rows (decision 0011),
  through Room. No APK cost.
- **Table `search`** (FTS4): `notebook_id`, `page_id`, `source` and `text`; only `text` is indexed (the others
  are `notindexed`). One row per page and source: `TITLE` (page id empty), `TEXT` (typed text boxes), and later
  `PDF` and `HANDWRITING`. Pages are stored by id, not number, so moving pages needs no index change; numbers come
  from `NotebookMeta` when results are shown.
- **Table `search_pages`**: page id, notebook id and the stamp (length and time) of the page log the text was read
  from, like decision 0011's meta stamps.
- **Rebuildable from the packages:**
  - Titles are written together with the notebook row, in the same transaction, so they can never drift apart.
  - Typed text is indexed in the write lane about 1.5 s after the last text change on a page (debounced, so
    typing or undoing several times reads the page once). The page log's stamp is taken before the page is read,
    so a change in between leaves a stale stamp, not stale text.
  - After the library has loaded, a background pass compares every page's log stamp with `search_pages`
    (file sizes and times only) and re-reads the pages that differ. That repairs a crash before the debounce ran,
    a restored backup, and an index that was dropped by a schema change.
- **Text is prepared the same way for indexing and searching:** "ß" and "ẞ" become "ss" (the tokenizer leaves
  them), everything else is left to `unicode61`. A query is split into words; each word becomes a prefix term and
  all must match. Words are lowercased first, so a typed "OR", "AND" or "NOT" is a word, not an operator, and
  quotes or stars in the query cannot break the match expression.
- **Ranking without bm25:** titles first, then typed text, then the rest; within a source, recently changed
  notebooks first. Trashed notebooks are left out in the query (joined with the notebook rows).
- **Schema version 2.** As decided in 0011, a schema change drops the database; the library rows and titles are
  rebuilt by the next load, page text by the background pass.

## Not chosen

- **FTS5 with a bundled SQLite:** better ranking, but about 1 MB more for every user and a second SQLite in the
  app, for a ranking that titles-first already does well enough for notes.
- **A search index of our own (an inverted index in files):** more code, our own crash safety, and no gain over
  SQLite.
- **Indexing from the editor (it has the page in memory):** cheaper, but text changed in other ways (duplicate,
  restore, a future import of text) would be missed. The repository sees every page write, whoever made it.

## Limits

- Prefixes only match the start of a word: "übung" does not find "Matheübungen". German compound words would
  need a different tokenizer; not planned.
- FTS4 counts words, not letters: one-letter queries work but match many words.

## Addendum (M2-T12, 2026-11-29): notebook search and highlights

- Notebook search observes FTS results filtered by notebook id and page id. Room refreshes them after an index
  write. The editor maps stable page ids to the current notebook order for labels and navigation.
- Highlights are transient and computed for the visible page. Typed text uses the same Android layout as the
  page. PDFium supplies word bounds in displayed page points, accounting for rotation and cropping. Preparing and
  displaying highlights leaves the ink renderer and tile cache untouched.
- The overlay draws up to 512 rectangles per source on a page. This bounds drawing work for unusually dense pages.
