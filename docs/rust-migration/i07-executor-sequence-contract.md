# I07 — effect executor sequence contract (requirements only)

**Status: NOT APPROVED / no implementation.** This contract states the ordering and ownership evidence a future adapter must satisfy. It does not define production effect kinds because I05’s current kinds are synthetic and have no mapped Java executor.

## Required sequence

For each batch, the existing domain owner must serialize the following sequence as one logical acceptance boundary:

1. Capture an immutable input snapshot, account slot, session generation, and source revision/request token from the current owner.
2. Run the reducer as pure computation. It may return a candidate state, ordered intents, and diagnostics; it must not touch SQLite, preferences, network, UI, callbacks, or owner state.
3. Return to the authoritative owner serialization point and revalidate the complete captured token against the current owner. A mismatch discards the whole candidate before any state publication or intent dispatch.
4. Validate candidate revision/ordering against the owner’s current committed revision. Resolve duplicate batch/event IDs and cancellation according to Java-oracle behavior; reject stale or conflicting candidates without partial application.
5. Commit/publish accepted local state through the existing owner. For SQLite effects, use the existing `MessagesStorage` methods and their owning `storageQueue`; no adapter or Rust database writer is allowed.
6. Dispatch each accepted intent through exactly one existing effect executor, in the oracle-defined order. Record/advance the dispatch identity at the owner’s serialization boundary so a retry or duplicate callback cannot dispatch the same logical intent twice.
7. Deliver completion/notification only after the required state/effect outcome is known, through the existing callback/thread contract. Revalidate owner identity before any delayed UI publication.

The contract must define whether durable state commit and intent dispatch are one transaction, an outbox-like staged sequence, or intentionally separate. It must not call effects “exactly once” merely because reducer output is deduplicated in memory. Process death between commit and dispatch/ack must have an evidenced recovery rule.

## Ordering and failure rules

- **One serialized mutation owner:** state revisions and accepted intents must be ordered by one existing owner queue/lock. The current source demonstrates `MessagesStorage.saveDiffParams` posting to `storageQueue`; it does not establish serialization for an unspecified domain or all controller effects.
- **Revalidation before every externally visible action:** the account/session token must be valid immediately before state publication and before any effect that can be delayed or cross-thread. If owner change can occur between state commit and an effect, define the atomicity/compensation policy explicitly.
- **No partial batch acceptance:** either the entire reducer candidate is accepted under a documented transaction/boundary, or the resulting partial semantics are explicitly proven against the Java oracle. The candidate I05 `apply_batch` mutates its own state and returns data; it does not implement an application commit protocol.
- **Cancellation has a cutoff:** cancellation may remove only undispatched pending intents unless the legacy owner proves a reversible executor. Once an effect has crossed its dispatch point, a cancellation event cannot silently pretend it was undone.
- **Errors do not trigger hidden retries:** retry ownership, idempotency key, backoff, duplicate suppression, and user-visible failure handling belong to the existing executor. Reducer/adapter errors must not independently retry network or storage work.
- **Queue/thread handoff is explicit:** do not block the UI thread waiting for reducer work or storage/network I/O. Do not invoke Java callbacks while holding a Rust lock. Bound inputs, outputs, and pending intents.

## Static review of the current reducer

`Tools/rust-migration/i05-reducer/src/lib.rs` has no storage/network/UI API and only builds synthetic state plus `pending_effects`; this supports the claim that this candidate itself has no external executor. It does **not** prove an application effect runs once.

The candidate’s `seen` and `held` sets are process-local reducer fields. A held revision is inserted by revision key with `or_insert`; duplicate detection checks event IDs in seen/held entries. There is no durable acceptance record, intent dispatch record, storage transaction, account lifecycle hookup, or Java differential oracle. `CancelIntent` removes a matching item only from the in-memory pending vector. These semantics remain candidate behavior, not verified application behavior.

`MessagesStorage` owns a private `SQLiteDatabase` and `storageQueue`; its constructor schedules open on that queue and `saveDiffParams` posts the write there. That is a concrete serialization example, not a general adapter API. `AccountInstance` exposes existing account-scoped controller/storage/network objects. The reviewed `selectedAccount`, `UserConfig.clearConfig`, and account-slot singleton paths do not supply a monotonic session-generation token. These source constraints are captured in `i07-effect-owner-crosswalk.md`.

## Evidence required to approve a future sequence

1. Pick one real domain and name source snapshot/state methods, owner queue/thread, and every effect kind with one executor method each.
2. Derive Java-oracle traces for duplicates, gaps/order, stale generation, cancellation before/after dispatch, callback duplication, executor error, and process death at each boundary. Run the Rust/Java differential harness.
3. Establish a lifecycle-owned generation that changes on logout/login in the same slot, then prove stale candidates are rejected before publication and effects.
4. Demonstrate idempotent restart behavior when process death occurs after state commit and before intent ack, using the actual legacy owner and isolated synthetic fixtures.
5. Attach exact source/build, fixture, command, and run receipts for I06/J07. Current I06 model tests and J07 plan are not runtime receipts; J07 remains NOT RUN.
6. Review that there is one SQLite writer (`MessagesStorage`), one executor per intent, no shadow execution, no unsafe downgrade/schema reset, and no adapter callback that bypasses the owner.

Until this evidence exists, no ordering or exactly-once claim can be made for I07, and the Java controller/storage owner must remain authoritative.

## Sources reviewed

- `Tools/rust-migration/i05-reducer/src/lib.rs`
- `Tools/rust-migration/fixtures/reducer-events.json`
- `Tools/rust-migration/storage_model.py` and `test_storage_model.py`
- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java`
- `TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java`
- `TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java`
- `docs/rust-migration/i07-effect-owner-crosswalk.md`
- `docs/rust-migration/db-process-death-rollback-qa.md`
