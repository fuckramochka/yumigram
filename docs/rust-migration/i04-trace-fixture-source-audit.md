# I04 — synthetic trace/source crosswalk

**Disposition: PARTIAL / NOT VERIFIED.** The six traces in `Tools/rust-migration/fixtures/reducer-events.json` are hand-authored candidate expectations. Source review found no production reducer or revision/event-ID protocol to which their operations can currently be bound. No Java oracle output or differential runner exists. This is a read-only source audit; no tests were run.

## Trace-to-source mapping

| Trace | Candidate behavior | Production source evidence | Missing oracle evidence |
| --- | --- | --- | --- |
| I04-01 | duplicate `event_id`, contiguous `revision`, `increment_once`, `set_flag` | No matching event-ID dedupe/revision reducer or `count`/`flags` domain state was identified. | Identify real owner methods and derive duplicate/retry order and state outputs from Java/Kotlin. |
| I04-02 | hold revision 2, then apply it after revision 1 fills the gap | No production revision sequence or held-event buffer was identified in the reviewed account/storage owners. | Determine whether source behavior buffers, drops, retries, or reorders such work; record observed outputs. |
| I04-03 | leave revision 6 held while revision 5 is absent | Same gap: `revision` and `held` are fixture/candidate fields, not a located application contract. | Establish timeout, gap recovery, memory bound, and process-restart behavior from a real owner. |
| I04-04 | reject another account and stale generation | `AccountInstance` routes by a stable integer slot; `LaunchActivity` changes selected slot; logout clears `UserConfig` and storage. These are owner boundaries, not an exposed monotonic session generation. | Show an existing token that changes on same-slot logout/login, or get a lifecycle owner to provide one; derive late-callback behavior from source. |
| I04-05 | emit then cancel a pending `refresh_projection` intent | No production executor maps this invented intent kind to an API. Candidate reducer only returns intent data. | Pick one actual domain operation, identify its single Java/Kotlin executor/queue, and derive pending/cancel/dispatch behavior. |
| I04-06 | cancellation after an intent is no longer pending is ignored | No production pending-intent lifecycle or cancel API was found for this candidate operation. | Establish the race boundary when cancellation arrives before/after the real owner dispatches or commits an operation. |

The fixture’s `account` values are synthetic labels; a real source route uses account slots. Its `generation`, `revision`, `event_id`, `count`, `flags`, `pending_effects`, `held`, and `ignored` result fields do not map to a demonstrated production data model. `increment_once`, `set_flag`, `emit_intent`, and `cancel_intent` are fixture-only operation names. In particular, `refresh_projection` is not evidence of an existing controller command.

## Existing owner boundaries

- `AccountInstance` is a cached per-slot accessor for `MessagesController`, `MessagesStorage`, `ConnectionsManager`, and `UserConfig`; its slot identity does not distinguish sessions reusing that slot.
- `LaunchActivity.switchToAccount` updates the selected account and posts `activeAccountChanged`. Selection alone does not supply a reducer event revision or session generation.
- Logout/reset paths in `MessagesController` and `UserConfig` clear account state and storage. These are suitable lifecycle cases for a future oracle, but inspection did not reveal a monotonically incremented session generation in the reviewed APIs.
- `MessagesStorage` owns SQLite and serializes demonstrated writes on `storageQueue`. I04 traces contain no production-shaped storage operation and do not prove any DB transaction, retry, or crash semantics.
- No I04 candidate intent has a confirmed legacy executor. A reducer candidate must not infer ownership from the presence of these unrelated APIs or write through a second path.

## Gap to close

1. Select a real bounded domain operation and name its state owner, input, executor methods, and serialized queue.
2. Derive all six relevant traces from that implementation, including the actual account-switch/logout boundary. Record state, ignored/retried work, cancellation, and emitted effects as observed Java/Kotlin results.
3. Resolve whether source has ordering/revision semantics at all; do not impose the fixture’s contiguous-revision rule without source evidence. Add behavior for retries, conflicting work, recreation, and same-slot relogin if applicable.
4. Feed the same cases to the Java oracle and Rust candidate through a differential runner. The existing four Rust unit cases do not read `reducer-events.json` and are not parity evidence.
5. Bind any effect intent to exactly one existing owner executor and revalidate the authoritative account/session token at that owner’s dispatch point. I06/J07 storage and process-death evidence remains separate and unrun.

## Sources reviewed

- `YUMIGRAM_RUST_BACKLOG.tsv` — I04–I07.
- `Tools/rust-migration/fixtures/README.md`, `reducer-events.json`.
- `Tools/rust-migration/i05-reducer/src/lib.rs`.
- `TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java`, `UserConfig.java`, `MessagesController.java`, `MessagesStorage.java`.
- `TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java`.
- `docs/rust-migration/i07-effect-owner-crosswalk.md`, `i05-reducer-parity-gap-audit.md`, `storage-transaction-oracle.md`.
