# H10/I07 — effect dispatch parity map

**Status: NOT VERIFIED / NOT SATISFIED.** The Rust reducer is a synthetic local-state model and does not have a production effect executor. No app wiring or tests were changed or run for this map.

| Rust operation | Reducer behavior | Current Java owner evidence | Unresolved parity |
| --- | --- | --- | --- |
| `IncrementOnce { by }` | Saturating addition to synthetic `State.count`; advances a synthetic revision. | No production counter/domain operation identified. | State meaning, Java overflow behavior, durable idempotency key, and transaction boundary are undefined. |
| `SetFlag { key, value }` | Inserts a key/value into an in-memory `BTreeMap`. | `UserConfig`/preferences and `MessagesStorage` own different real state families; no flag key has been mapped. | Key schema, owner, persistence, rollback, and notification behavior are undefined. |
| `EmitIntent { id, kind }` | Appends data to `pending_effects`; no effect is executed. Fixture kinds such as `refresh` are synthetic. | `AccountInstance` exposes per-slot `MessagesController`, `MessagesStorage`, and `ConnectionsManager`; this routes to owners but does not define an intent executor. | No intent kind maps to a concrete Java/Kotlin method, callback, network request, UI effect, or owning queue. |
| `CancelIntent { intent_id }` | Removes every pending item with that ID; reports `IntentNotPending` when none exists. | Existing source owners have their own cancellation and lifecycle mechanisms; no matching effect/cancel pair has been identified. | Whether cancellation can race with dispatch, whether IDs are unique, and what “cancelled” means after an effect starts are undefined. |

## Existing owner boundary

`AccountInstance` is cached by integer account slot and returns per-slot controllers. `BaseController` stores that slot and obtains its `MessagesStorage` through the same `AccountInstance`. `MessagesStorage` creates a storage queue per account instance; its queued write APIs post to that owner queue. These are concrete existing ownership boundaries, but none is a mapping for the reducer's synthetic intent kinds.

The reducer carries `owner_account` and `owner_generation`, but Java's inspected account APIs expose a slot and current user identity, not a demonstrated monotonic lifecycle generation for same-slot logout/login. A slot or user ID alone is not evidence that late work from an earlier session is rejected.

## Required dispatch proof

For a selected real domain, each effect must identify one existing owner method and its queue/thread, input and output semantics, duplicate/retry behavior, cancellation point, and state-commit order. Revalidate account/session ownership at that owner's authoritative apply point. SQLite writes must remain on the existing `MessagesStorage` path and queue; the reducer must not become a second writer. Oracle receipts must compare both the visible state transition and the ordered effect result, including stale/repeated callbacks.

Until a real operation, executor method, lifecycle token, and Java oracle are named, no H10 reducer intent can be called Java-parity-compatible and no production dispatch mapping is established.

## Source-backed callback/queue example (not an I05 mapping)

`UserNameResolver.resolve()` captures one fixed `currentAccount`, submits through that account's `ConnectionsManager`, and marshals the response callback through `AndroidUtilities.runOnUIThread`. In that UI callback it updates `MessagesController` users/chats, then calls `MessagesStorage.putUsersAndChats(..., false, true)`, whose `useQueue` branch posts the DB work to `storageQueue`. Its returned cancellation closure removes the username's shared consumer entry and cancels the captured `reqId` through the same account's `ConnectionsManager`.

This is a concrete pattern only: owner-scoped request ID, UI-thread controller mutation, and queued storage mutation. It does not provide a session-generation check or prove cancellation after callback dispatch; the resolver also has no such generation token. A future I05 executor must name its own concrete method and preserve the actual callback/queue boundary rather than treating the reducer's pending intent as already executed.

`YumiUpdateActivity` provides a separate callback-owner pattern for its developer update flow. Each `DeveloperOperation` captures account slot, client user ID, view, and activity; `acceptsDeveloperOperation()` requires the same active operation object and rechecks slot/current user before accepting lookup, progress, success, or error callbacks. Artifact success retains that operation as `devArtifactOwner`, and install eligibility rechecks owner plus view/activity identity. This is evidence for identity revalidation at every delayed callback and at install entry, not a monotonic session-generation guarantee and not an I05 intent mapping.
