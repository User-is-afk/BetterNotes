# Search index (M2-T9)

Date: 2026-11-28

- **Done:** decision 0014: FTS4 with the `unicode61` tokenizer in `library-index.db` (schema version 2, so the
  index is dropped and rebuilt once on update). FTS5 is not in Android's SQLite and would cost about 1 MB of
  bundled SQLite, so it was not chosen; this costs 16 KB of APK. Tables `search` (one row per page and source:
  title, typed text, later PDF text and handwriting) and `search_pages` (page log stamps). Titles change in the same
  transaction as the notebook row. Typed text is indexed in the write lane 1.5 s after the last text change on a
  page; `NotebookRepository.checkSearch()` runs once per start in the background (`AppContainer.checkSearchOnce`)
  and re-reads pages whose log changed, drops pages that are gone. `NotebookRepository.search()` returns hits
  with page ids and marked snippets, titles first, trash left out. "ß" is folded to "ss" on both sides.
- **Tests:** `SearchTextTest` (plain JUnit), `RoomSearchIndexTest` (real FTS4 under Robolectric: insert, update,
  delete, rebuild, umlauts, prefixes, "Mathe" finds "Mathematik", trash, ranking, snippets, odd queries, 1,000
  notebooks), `SearchRepositoryTest` (debounce, strokes do not read the page, rename, trash, delete, duplicate,
  the repair check).
- **Not yet:** no search screen (M2-T11, M2-T12). Search speed on the tablet is measured with M0-T9.
- **Next:** see "Next step" above.
