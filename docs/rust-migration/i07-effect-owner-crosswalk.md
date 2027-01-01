# I07 — source owner crosswalk (no implementation)

**Disposition: ownership is partly identifiable, adapter contract is not yet bindable.** Source inspection confirms the account-slot controller/storage APIs and a serialized SQLite queue. It does not reveal a monotonic account-session generation owner or a real I05 domain whose effect intents can be mapped to concrete executor methods. I07 remains blocked; no adapter or wiring is approved.

## Owner APIs observed

| Concern | Source evidence | I07 implication |
| --- | --- | --- |
| Account slot selection | `LaunchActivity.switchToAccount` changes `UserConfig.selectedAccount` and posts `activeAccountChanged` ([LaunchActivity.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java:1228)). `UserConfig.loadConfig` restores `selectedAccount` from preferences ([UserConfig.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java:291)). | This is a selected slot, including a persisted UI selection. It is not an operation/session generation and cannot alone reject late work after same-slot relogin. |
| Per-slot owner access | `AccountInstance` is a cached singleton indexed by account slot and exposes `MessagesController`, `MessagesStorage`, `ConnectionsManager`, and `UserConfig` ([AccountInstance.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java:8)). | It is a route to existing owners, not a lifecycle epoch provider. The stable singleton identity does not distinguish successive sessions in one slot. |
| Logout/reset | `MessagesController` invokes `UserConfig.clearConfig`, cleans account preferences, and later calls `MessagesStorage.cleanup(false)` ([MessagesController.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java:14448)). `clearConfig` clears preferences and resets in-memory identity/config fields ([UserConfig.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java:471)). | These are concrete lifecycle boundaries to cover in a future oracle. The inspected methods do not increment or expose a session generation. `getClientUserId()` is cleared on logout and is not a monotonic token. |
| SQLite owner and serialization | `MessagesStorage` owns a private `SQLiteDatabase` and `storageQueue`; construction schedules DB open on that queue and exposes `getStorageQueue()` ([MessagesStorage.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java:81), [constructor/accessors](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java:234)). `saveDiffParams` posts its write to `storageQueue` ([MessagesStorage.java](/home/user/yumigram/TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java:1784)). | For SQLite-affecting intents, the existing `MessagesStorage` method/queue is the only source-supported owner candidate. A future adapter must not write through the database accessor or add a writer. The exact target method depends on a real domain operation. |
| Network/UI/prefs owners | `AccountInstance` exposes `ConnectionsManager` and `MessagesController`; account selection and notifications are driven by existing UI/controller paths. `MessagesController` logout has its own lifecycle sequence. | These APIs identify existing owner families only. No I05 intent maps to a concrete RPC, UI callback, or preference operation, so an exactly-once dispatch table cannot be written yet. |

## I05 intent mapping status

The I05 reducer operations are synthetic: `IncrementOnce`, `SetFlag`, `EmitIntent { id, kind }`, and `CancelIntent`. The `count`, `flags`, `revision`, `seen`, and `held` structures have no identified production domain counterpart. In the sample, `kind: "refresh"`/`"refresh_projection"` is only fixture text; it is not an observed `MessagesController` or `MessagesStorage` command.

Therefore the only safe current statement is:

- I05 itself has no executor and returns candidate intent data.
- `MessagesStorage` is the identified SQLite writer and serializes the demonstrated `saveDiffParams` path on `storageQueue`.
- No existing method has been proven to consume I05 intents, so there is no evidence yet for exact-once application, retry idempotence, or cancellation after dispatch.

Do not turn the synthetic intent kinds into an adapter API. First select and document one real bounded domain operation, identify its current Java/Kotlin state owner and every effect executor, then derive I04 traces from that owner.

## Generation finding

The inspected source uses account slot (`currentAccount`/`selectedAccount`) and user identity (`getClientUserId`) in owner checks. Those checks can be useful for their current UI flows, but the reviewed lifecycle APIs do not expose an account-session generation that increments on logout/login or same-slot reuse. No account-generation field exists in the I05 Java-facing API because I05 is standalone.

Before adapter review, source owners must either expose a generation with defined creation, increment, and thread rules, or demonstrate an already-existing equivalent token that changes across same-slot relogin. Capture it before reducer work and compare it at the authoritative owner serialization point before publishing state or dispatching intents. Until then, stale-account-impossible is unproven.

## I06/J07 evidence cross-check

- I06 remains synthetic: `storage_model.py` models a copied Python dictionary and an equality check over `(account, generation)`. It does not call any Java owner API, SQLite wrapper, or preference owner. The transaction oracle document explicitly calls for mapping to real owner operations and temporary SQLite/preferences fixtures.
- J07 has a detailed seven-case plan in `db-process-death-rollback-qa.md`, but the document says **NOT RUN**. It contains no method-level mapping or runtime receipt. In particular, the planned A→B generation switch requires a generation source that the inspected account APIs do not currently provide.
- Backlog I04–I07 and J07 remain `NOT_STARTED`; this source crosswalk is not evidence of completion.

## Minimum concrete follow-up before I07

1. Name one production domain operation and list its legacy input/state owner, reducer-equivalent pure portion, and exact effect intent fields.
2. For every intent kind, point to one existing executor method plus its owning queue/thread and establish how duplicate callbacks/retries are made harmless. Preserve `MessagesStorage` as sole SQLite writer.
3. Add or identify an account-session generation owned by existing lifecycle code; verify same-slot logout/login and late completion at the owner apply boundary.
4. Derive Java oracle traces, run I05 differential checks, then map I06 and execute the isolated J07 crash/restart matrix with exact receipts.

## Sources

- `TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java`: `switchToAccount`
- `TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java`: per-slot controller accessors
- `TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java`: `selectedAccount`, `loadConfig`, `clearConfig`
- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java`: logout path
- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java`: queue ownership and `saveDiffParams`
- `Tools/rust-migration/i05-reducer/src/lib.rs` and I04/I06 fixtures
- `docs/rust-migration/storage-transaction-oracle.md`, `db-process-death-rollback-qa.md`, and `domain-adapter-gate.md`
