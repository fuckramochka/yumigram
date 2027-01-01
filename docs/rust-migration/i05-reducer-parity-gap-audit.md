# I05 — pure reducer parity gap audit

**Disposition: PARTIAL / NOT VERIFIED.** `Tools/rust-migration/i05-reducer/src/lib.rs` is a synthetic Rust candidate with four unit cases. It is not connected to an application call site and has not been compared to a Java/Kotlin reducer oracle. The backlog row remains `NOT_STARTED`.

## What the candidate covers

The Rust model holds an account label, generation and revision, boolean flags, a count, pending effect intents, plus in-memory `seen` event IDs and future revisions. Its four tests cover contiguous events with a duplicate ID, one future revision then gap fill, owner/generation rejection, and adding then cancelling a pending intent. Effects are data only: there is no storage, network, UI or intent executor in this crate.

I04's `reducer-events.json` has six hand-authored traces. The fixture README explicitly marks them as candidate expectations, not observations of current Java behavior. The four Rust tests do not consume that JSON, and there is no shared Java/Rust differential harness. Therefore the apparent overlap does not establish parity.

## Unsettled behavior before parity can be claimed

- **Owner token does not match the discovered production shape yet.** The candidate's `owner_account: String` and `owner_generation: u64` have no identified production constructor or adapter mapping. `AccountInstance` is a static per-slot singleton indexed by `int currentAccount`, and routes to `MessagesController`, `MessagesStorage`, `UserConfig` and other per-account owners; `BaseController` captures that same slot. `UserConfig` exposes activation and client user ID, and `clearConfig()` clears the current identity, but these inspected APIs do not provide a monotonically advancing account/session generation. A client user ID can identify the current user, but does not by itself distinguish an old async result from a later reuse of the same slot/user. Do not equate unrelated request-local `generation` counters with an account lifecycle token.
- **Storage ownership is concrete, while reducer-to-owner dispatch is not.** `MessagesStorage` is a `BaseController` for one account slot and creates a `storageQueue_<slot>` on which database work is posted. The I05 `Intent { id, kind }` has no production intent enum, owner method, queue mapping, or dispatch validation point. Its generic data shape therefore does not establish that returned work can be applied once by the current owner without a second writer or stale callback.
- Identify the authoritative Java/Kotlin state owner and methods, then derive expected outputs from that implementation for all six I04 traces. Settle whether revisions, event IDs and cancellation have the candidate semantics before treating any fixture expectation as normative.
- Compare full outputs: state, ordering, ignored reasons, held events, cancellation, errors and returned intent order. Add cases for repeated IDs while held, two different events claiming one revision, events arriving across separate batches, and filling a gap after a conflicting revision.
- Define and compare overflow and malformed-input behavior. The candidate uses `u64` revisions/generations and saturating `i64` count addition; it accepts unbounded strings and does not define a serialization/error boundary. Those choices are not verified against the legacy owner.
- Establish lifecycle semantics. `seen` and `held` are process-local and are lost on recreation; no fixture or source mapping proves whether that is compatible with Java retry, restart or account-slot reuse behavior.
- Map every intent kind to exactly one existing legacy owner/executor and prove the generation is checked again at dispatch. The candidate itself cannot prove exactly-once effect execution or stale-result rejection at the side-effect boundary.
- Keep `MessagesStorage` as the sole SQLite writer. The synthetic I06 storage model is not a SQLite parity test and does not prove crash/rollback behavior; J07 separately has no crash/restart receipt.

## Minimum evidence to close I05

1. Record exact Java/Kotlin source owner and capture a reproducible baseline for each I04 trace, including observed state and emitted intent list.
2. Feed the same serialized cases to the Java oracle and Rust candidate with a differential runner; add the conflict, retry, overflow and malformed-input cases above.
3. Bind results to exact source/corpus hashes and report command plus exit status. Do not count candidate-only Rust unit tests as Java parity evidence.
4. Document the single legacy executor for each intent and the account-generation validation point. Keep execution outside the reducer; defer integration decisions to I07 after I06/J07 gates.

## Production-owner crosswalk (source inspection)

| Production API found | Relation to the I05 candidate | Still missing |
|---|---|---|
| `AccountInstance.getInstance(int)` and per-account getters | Canonical slot is an integer; controller/storage/config instances are selected by that slot. | Frozen mapping for candidate account identity and lifecycle token. |
| `UserConfig.isClientActivated()`, `getClientUserId()`, `setCurrentUser()` and `clearConfig()` | Exposes current activation and user identity for a slot. | A generation increment/check contract tied to logout/relogin and late callbacks. |
| `MessagesStorage(int)` and `getStorageQueue()` | One storage instance/queue is constructed for a slot; database remains a Java owner. | Mapping each proposed state mutation/intent to exact Java method and queue, including cancellation/retry rules. |
| Rust `Intent { id, kind }` | Candidate only carries untyped intent data. | Production intent catalog, payload schema, executor method, owner-token revalidation and exactly-once evidence. |

These source shapes refine the I07 crosswalk; they do not identify a reducer-compatible Java oracle. Source references: `TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java:8-106`, `BaseController.java:8-17`, `UserConfig.java:233-267,471-490`, and `MessagesStorage.java:81-88,234-246`.

## Sources

- `YUMIGRAM_RUST_BACKLOG.tsv`, I04–I07 and J07.
- `Tools/rust-migration/fixtures/README.md` and `fixtures/reducer-events.json`.
- `Tools/rust-migration/i05-reducer/src/lib.rs`.
- `docs/rust-migration/storage-transaction-oracle.md`, `domain-adapter-gate.md`, and `i07-domain-gate-gap-audit.md`.
