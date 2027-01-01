# D05 — lifecycle oracle readiness audit

Status: **NOT RUN / BLOCKED**. D05's backlog acceptance requires offload lifecycle QA after D04; the repository has a scenario plan, not executable evidence. D04 is not implemented and C04 has no attached-device baseline.

## Coverage already specified

`music-offload-qa-plan.md` and `music-worker-design.md` name the key sequences: UI/background callback delivery, new-list-wins, stop/dismiss, out-of-order rapid queries, account switch, rotation/reopen, playlist/category switch, empty/large/duplicate/null inputs, and failure/fallback. They call for deterministic executor control and checks before/after draining queues. Existing `MusicLibraryOwnerTest` and `MusicLibraryDeliveryTest` cover selected owner/delivery policy cases; their presence is not a D05 run receipt. The plan itself warns that `run-library.sh` inclusion must be confirmed before counting those helpers as executed coverage.

## Unverified acceptance contracts

| Contract | Required observable | Current gap |
|---|---|---|
| Thread ownership | Only owner/UI thread touches `MessageObject`, Views, adapter, `DiffUtil`; worker consumes immutable captured data | No D04 production worker or Android thread assertion receipt |
| Latest request wins | Deliberately complete old list/query after new; old result cannot alter rows, selection, loading or empty state | Generations are described; no D04 integration or execution receipt |
| Lifecycle invalidation | Complete queued work after stop, dismiss, close and rotation/reopen; old instance cannot publish or remain retained | No lifecycle instrumentation or weak-reference result |
| Account/list isolation | Switch account and playlist while work is pending; no cross-owner rows, metadata, prefs or callbacks | Existing helper coverage is partial; no integrated account-switch receipt |
| Oracle parity | Exact Java row identity/order, group counts/order, category and UI state on fixtures | D02 fixture edits were not run; executable reference corpus is incomplete/unverified |
| Failure and queue control | Rejected/throwing work preserves legacy UI; rapid inputs are bounded/coalesced without permanent spinner | Design only; no production executor/fallback evidence |

## Differential corpus needed

Run the same canonical inputs through the existing Java projection and candidate path once D04 exists. Include empty and single-entry lists; large seeded C03 data; Unicode including supplementary characters and locale-sensitive casing; null/empty title, author and album; duplicate references/IDs with distinct dialog/account identity; equal artist/album sort keys; group insertion order and exact-key filtering; downloads changing between capture and apply; ALL/RECENT/FAVORITES/`list/<name>` plus Artists/Albums transitions; rapid queries and out-of-order load completions; stale account generation; stop/dismiss/reopen; and worker rejection/exception. For every run save expected and observed ordered row identities, group names/counts, selected list/category, loading/empty state, owner/load/query generation, callback thread, applied/rejected result, fixture hash and command/output. Keep timing separate from correctness.

## Exit sequence

1. Complete and execute D02 Java oracle fixtures; freeze expected outputs and fixture hash.
2. Obtain C04 baseline trace and implement D04 only with documented immutable capture owner, request tuple, executor policy and main-thread apply/fallback boundary.
3. Extend host tests with deterministic queued executors, then execute them on Java 17 and record command/output; run Android rotation/close/account-switch instrumentation on a disposable fixture account and exact APK.
4. Compare every D02 fixture and lifecycle sequence against the Java oracle. D05 can be marked passed only with these receipts; a written plan or isolated Rust tests do not satisfy it.

No tests, benchmarks or device runs were performed for this audit. No lifecycle correctness, parity or speed claim is made.
