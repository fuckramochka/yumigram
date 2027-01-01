# D04 / D05 — production Java music projection worker candidate

**Source implementation and synthetic host checks passed; default remains off.**
Base: optimization `95edd4fe34b30ccc1e70583fba4dc9f607b48f76`; applicable to
the candidate tree containing the files below. No APK, device run or speedup is
claimed. C04/C06/J05 remain open. This Java worker is the measured-boundary
preparation for Rust replacement, not a claim that the Android UI is in Rust.

## Code and owner boundary

- `MusicLibraryDialog` captures metadata using the existing UI-owner
  `MessageObject` title/author accessors and album preference (album category
  only). The dialog retains source wrappers and list identities; the worker
  never receives a wrapper, view, activity, preference, or controller.
- `MusicLibraryProjection.Corpus` contains only immutable indexed metadata,
  preserving exact order, duplicate references and Java null normalization via
  the existing `MusicLibraryFilter.snapshot` oracle. Each new corpus is indexed
  (normalized and sorted) once by the worker. Every filter request copies fresh
  downloaded flags, category, group, raw query, account/user, load token and
  revision; the index is reused across queries. No truncation or invented caps.
- A dedicated one-thread projection executor (separate from controller storage
  IO) coalesces at most one newest pending request alongside one running
  request. UI callbacks use weak references to the original dialog. Stop
  retires the gate, clears pending work and shuts the executor; already queued
  delivery cannot touch the retired dialog.
- The active load's `Loads` token, original controller identity (existing
  `MusicLibraryController.isCurrent`, made package-visible), selected account
  and latest filter revision gate application. The candidate uses existing
  account-change and logout notifications to dismiss a retired window; this
  observer is not added to the legacy path. Account switch-away/back, list
  changes, typing before debounce fires and stop/restart all retire stale
  projection work.
- UI reconstructs rows by source index and retains exact wrapper identities,
  then computes/apply `DiffUtil` and count/loading/empty state on UI as required
  by D03. List/category changes still clear old rows immediately; old results
  shown while an asynchronous query/group transition is pending cannot trigger
  playback or row actions. Loading text is retained until current projection
  completes. Worker rejection/failure recomputes via immutable Java oracle on
  UI (same accepted request, no cross-owner fallback).
- `rust_music_projection_worker` boolean in existing per-account/user music
  prefs, **false by default**, sampled at dialog construction; no public
  settings change. For a local isolated test owner, set true using that owner's
  normal `lib.prefs.edit().putBoolean(..., true).apply()` before opening a fresh
  dialog. Do not change live users' preference or enable by default until paired
  device gate. Legacy synchronous path remains available and retains normal
  layout, grouping, order, query behavior, account observer policy and playback.

## Host receipts and limitations

Commands (JDK 21, Java source/target 17):

    bash Tools/player-tests/run-library.sh
    bash Tools/player-tests/run-music-projection.sh
    python Tools/player-tests/check_music_projection_dialog.py

- Existing Java oracle: **19** checks; source syntax parser passed.
- Production worker/corpus/gate: **43,624** assertions on empty/seeded Unicode,
  null, duplicate, sort/group/query/download outputs, source identity, input
  immutability, bounded scheduling, debounce/replacement, close/reopen and
  executor rejection. Synthetic queued executors; not Android scheduling proof.
- Actual extracted dialog entry methods and existing controller owner check:
  **67** checks passed with synthetic Looper/views/adapter/notification/executor.
  Both default and worker paths; inline/background load, loading until apply,
  stale query before debounce, old row action blocking, category/playlist/group,
  fresh downloaded flags, rejected executor fallback, account switch/reuse and
  stop/reopen. The actual Java syntax parser passed all three production files.
- No physical Android device, actual RecyclerView diff dispatch, data/account
  fixture, APK, allocation or timing receipt. Main-thread metadata capture,
  row reconstruction and DiffUtil remain in the path; measure those costs
  separately. The tests prove host parity of the scoped source, not a measured
  speedup, no regression on device, or safe default enablement.
