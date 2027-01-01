# D07 — music adapter boundary review

Status: design review only. No Android adapter or JNI/C ABI code is connected by this task.

## Candidate boundary

The current isolated `yumi-core` candidate accepts owned `Track<T>` values with title, author, album and `downloaded` captured as plain data. `snapshot` and `project` return owned rows (`Song`/`Group`) and do not need Android types. This is a plausible batch boundary after the UI/controller owner has resolved `MessageObject`s. Keep `MessageObject`, `View`, `Context`, preferences, storage, `MediaController`, queue actions and `DiffUtil` in the Android layer.

Candidate request: `(abi_version, account_generation, load_token, request_id, category, group, query, entries[])`. Each entry needs source identity sufficient to reconstruct `(account, id, dialogId)` and immutable title/author/album/downloaded values. Candidate result: same generation/token/request tuple plus ordered rows carrying source identity or group name/count. The adapter must reject stale tuples on the UI thread before it touches `visibleRows` or the adapter.

This tuple is a design sketch, not a finalized ABI. Do not invent account generation ownership: obtain it from the existing account/dialog owner. If no generation is exposed, retain the legacy route until the owner can prove stale account work cannot publish.

## Responsibilities

- Android owner: load catalog/list references, resolve message objects and media state, capture immutable bounded inputs, preserve queue/playback and row callbacks, validate result generation, run `DiffUtil`, update UI.
- Pure candidate: only source-derived projection, filtering, grouping and ordering over owned values. No filesystem checks, mutable controller access or Android calls.
- FFI adapter (if later approved): one batch call per projection, explicit ABI/version and lengths, checked input/output bounds, owned result conversion, stable error codes. No per-track JNI calls or pointers retained after return.
- Fallback: capability/ABI unavailable, unsupported bounds, or candidate error leaves the existing Java projection usable. Do not change visible empty/error/loading behavior.

## Known parity risks in current candidate

- `lower_root` is an approximation; Rust Unicode lowercase and Java `Locale.ROOT`/`String` behavior need shared vectors, including supplementary characters and locale-sensitive edge cases.
- Case-insensitive sort currently compares lowercase strings; Java `CASE_INSENSITIVE_ORDER` may differ for Unicode. Equal-key ordering must match the Java oracle.
- Source row identity cannot be inferred from a generic `T`; the future adapter needs explicit account/id/dialogId identity while preserving duplicate references exactly as Java does.
- Album metadata is intentionally cleared outside ALBUMS; search includes album only for ALBUMS. Verify this against executable Java oracle fixtures.
- Group key equality/order, empty keys, duplicate refs, downloads predicate timing and playlist `list/` category reset need exact cross-language oracle coverage.
- `snapshot` currently sorts the captured vector; stable/tie semantics are not established beyond candidate unit tests.
- Candidate tests are isolated Rust tests, not D02 differential tests. The Java test runner was unavailable during earlier work.

## Gates before any adapter implementation

1. D02 oracle executes and exports canonical expected rows for Unicode, duplicates, null/empty metadata, equal keys, group order, downloads, playlist reset and malformed input.
2. D05 lifecycle tests and D03 owner-thread audit prove immutable capture, latest-request-wins, stop/dismiss/account-switch rejection, and no retained UI objects.
3. C04 baseline trace exists on a physical device and C01 comparison shows a meaningful end-to-end opportunity after snapshot conversion and UI diff costs.
4. A07 selector and B05 capability handshake are implemented/reviewed; unsupported ABI and candidate errors demonstrably use legacy behavior.
5. A06 FFI ADR is narrowed to this exact data shape; integer widths, UTF-8/UTF-16 mapping, maximum counts/bytes, ownership, cancellation and panic/error behavior are specified.
6. Differential/property tests cover exact output identity/order and bounds; then measure kernel, conversion, JNI and full UI separately. No integration based on kernel-only speed.

## Evidence and status

Sources: `music-library-contract.md` (D01), `music-worker-design.md` (D03), `adr/ffi.md` (A06), `TMessagesProj/jni/yumi-core/src/music_index.rs` (D06 candidate). No app integration, Java oracle execution, JNI implementation, device trace or end-to-end measurement is evidenced here. D07 remains gated; this document does not claim parity or a performance gain.
