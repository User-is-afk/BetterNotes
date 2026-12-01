# library index

Date: 2026-11-27

- **Done:** M1-T15. Room index `library-index.db` (decision 0011, new libraries Room 2.8.5 and KSP 2.3.14): one row
  per notebook with the exact `notebook.pb` bytes and a stamp (file length and modified time). Start-up shows the
  library from one query, then compares stamps in the write lane (no file opened unless it changed) and repairs
  changed, new and missing packages; an empty or unreadable index falls back to reading the files and rebuilds.
  All list and index changes now happen in the serial write lane. Fixed on the way: a damaged `notebook.pb` could
  throw `IndexOutOfBoundsException` from the decoder and stop the whole library from loading; `ProtoCodec` now
  reports every damaged message as `IllegalArgumentException`. Tests: repository with a fake index (7 cases),
  Room index with Robolectric (round trip, damaged row, 2,000 notebooks: about 35 ms on the JVM).
- **Half done:** cold start with 2,000 notebooks is not measured on a device yet (needs M0-T9 benchmarks).
- **Next:** see "Next step" above.
