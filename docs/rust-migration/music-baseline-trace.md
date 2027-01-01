# C04 — music library baseline trace status and capture plan

## Device/runtime audit (2027-01-01)

- `adb` exists at `/usr/bin/adb`; `adb devices -l` returned no attached devices.
- Existing focused code/tests are present: `MusicLibraryDialog`, `MusicLibraryFilter`, `MusicLibraryDeliveryTest`, `MusicLibraryOwnerTest`, `MusicLibraryFilterTest`, and `Tools/player-tests/run-library.sh`.
- Therefore no real UI timing, frame trace, or device baseline was captured. Host-side Java tests or static inspection are not substitutes for the C04 device trace.

## Route to trace when an authorized fixture device is attached

1. Record device model, Android/API, refresh rate, build fingerprint, thermal/battery state, app build variant/commit and ABI. Use a synthetic seeded music corpus only; record corpus count and metadata distribution, no personal library.
2. Capture the current Java/UI route before edits: open Yumi music library, record cold dialog open and warm open, query typing/debounce and category/group changes. Capture main-thread slices and worker activity with Perfetto, plus process CPU/memory and frame timeline. Record exact start/end markers and raw trace path.
3. For each scenario, run a warm-up then at least 10 measured repetitions; alternate scenario order to reduce thermal/order bias. Keep the same device, corpus and build. Report median, p90, spread and dropped/missed frame counts, not a single best run.
4. Split measurements: library load/snapshot, `MusicLibraryFilter.snapshot`, `project`, DiffUtil, UI apply/bind, and end-to-end interaction. Do not combine setup/cache warmup with query timing. Include empty and representative long query, ALL/DOWNLOADS/ARTISTS/ALBUMS, grouped artist/album and playlist route.
5. Preserve raw Perfetto trace, command/log receipt, corpus seed/manifest and summary. Recheck thermal state; discard runs with throttling or unrelated background load and state why.

## Code facts useful for markers

`MusicLibraryDialog.filter()` calls `MusicLibraryFilter.project(indexedSongs, category, group, query, ...)`, replaces visible rows, computes a `DiffUtil` diff, dispatches it to the adapter, and updates quick-actions/empty/count visibility. `MusicLibraryFilter.snapshot()` captures title/author/album and precomputes a lowercased search index; artists and albums are sorted case-insensitively. These are candidate slices to mark, not timings.

## Current blocker / handoff

No ADB device is attached, so C04's required runtime baseline remains NOT_STARTED. Do not fabricate timings or claim a baseline from source inspection. D03 can proceed as design work using F01/D01 and the current music route; actual worker ownership/timing evidence must be filled from device tracing before implementation/acceptance.
