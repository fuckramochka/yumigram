# D01 source consistency audit

Read-only spot-check of `music-library-contract.md` against `MusicLibraryFilter.java`, `MusicLibraryDialog.java`, and the current `MusicLibraryFilterTest.java`. No tests were run.

## Discrepancies

- **D02 coverage list is stale/incomplete.** D01 says the test still needs Unicode, duplicate IDs, sort ties/order, empty/malformed values, group order, and playlist category reset. The current modified test now has representative assertions for Unicode search, duplicate source IDs, stable tied sort order, null metadata/empty group keys, album group order, and playlist category reset. Keep the limitation that these assertions exercise `MusicLibraryFilter` itself: they are not an independent differential oracle against a pre-change Java implementation, and malformed inputs beyond null metadata are not covered.
- **Request-generation test scope should be read narrowly.** The test exercises the `Loads` helper's token acceptance and stop/start behavior; it does not drive `MusicLibraryDialog.onStart`/`onStop`, asynchronous `MusicLibraryController` callbacks, or Android lifecycle delivery. D01 already lists those as unverified, so this is a clarification of evidence scope rather than a contradiction in the implementation claims.

The checked claims about 110 ms debounce, `Locale.ROOT` query normalization, category/group projection, Downloads predicate, row identity/content checks, and queue callback routing match the current source at the inspected callsites. This spot-check is not runtime verification.
