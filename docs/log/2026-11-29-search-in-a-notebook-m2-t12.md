# Search in a notebook (M2-T12)

Date: 2026-11-29

- **Code:** The editor opens search from the tablet toolbar, More on phones, or Ctrl+F. An observable Room query
  returns page hits for the open notebook and refreshes as its text is indexed. Results follow notebook order and
  next and previous wrap. The tablet shows a side panel and the phone shows a panel above the page.
- **Highlights:** Typed matches use the same Android text layout as the page. On a PDF page, PDFium maps word
  bounds to the displayed crop and rotation. Geometry is computed for the visible page and drawn in a transient
  Compose overlay that tracks pan and zoom. Page logs, tiles and the ink drawing path are unchanged.
- **Tests:** Scoped search and index updates, stable page IDs and navigation, Unicode match ranges, wrapped typed
  highlights, and the PDFium handle mapping. `notebook-search.png` and `phone-notebook-search.png` show the search
  results and typed highlights. The rotated-PDF device fixture compiled. Device execution and latency are pending.
