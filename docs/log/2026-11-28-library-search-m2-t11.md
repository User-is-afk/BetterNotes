# Library search (M2-T11)

Date: 2026-11-28

- **Code:** Search in the library header or Ctrl+F opens a focused field on both layouts. A 50 ms debounce
  coalesces input before querying the local index. Results keep index rank, group by notebook, and show the best
  marked snippet per page. Page labels follow the current notebook order. Title results open the notebook, and
  page results load their exact page by ID. The same ID-based navigation handles newly inserted PDF pages.
- **Tests:** Grouping coverage for rank, moved pages, duplicate and stale hits, and trash. Tablet and phone
  Roborazzi tests use a real Room index with title, typed and PDF search rows. They check Ctrl+F, page selection,
  loading the moved page in the editor controller, and clearing and closing a search. Golden screenshots are
  `library-search.png` and `phone-library-search.png`.
- **Pending:** Device search timing and the 1,000-notebook gate are tracked under M2-T15.
