# I07 — domain gate evidence audit

**Disposition: BLOCKED / NOT APPROVED.** This audit checks the current I07 gate against backlog I04–I07/J07 and Wave 7 requirements. It adds no adapter implementation or runtime evidence. The backlog still labels I04–I07 and J07 `NOT_STARTED`; existing artifacts are candidate scaffolding, not passed prerequisites.

## Evidence map

| Gate input | Evidence present | Gap that blocks I07 |
|---|---|---|
| I04 reducer traces | Synthetic reducer event fixture describes duplicate, order/gap, owner-generation and cancellation cases. | No trace derived from the live Java/Kotlin owner and no differential harness; expected snapshots alone do not establish parity. |
| I05 pure reducer | Separate Rust reducer returns candidate state/intents and has synthetic unit cases; it does not perform storage, network or UI effects. | No comparison to the legacy oracle, no production call site, and no proof its returned intents are consumed once. Reducer-local `seen`/`held` state is not durable state. |
| I06 storage plan | Synthetic transaction model covers candidate crash/reopen/account-generation expectations. `MessagesStorage` remains identified as authoritative SQLite writer. | Model is in-memory, not SQLite or app operations. No mapping to exact writer methods, isolated real SQLite/preferences fixture, forced termination, retry/reopen, or downgrade receipt. |
| J07 crash QA | Seven planned crash/rollback scenarios are recorded. | Scenarios are NOT RUN; no exact APK/source identity, device receipt, injected crash point, or observed post-restart state. |

## Blocking proof still needed

1. **Reducer parity:** derive oracle traces from the actual Java/Kotlin owner and compare legacy versus Rust state, event ordering, duplicate/gap handling, cancellation, errors, and intent sequence on identical inputs.
2. **Account generation:** identify the lifecycle API that creates and advances a session generation. Show capture and validation on the serialized owner queue; exercise logout/relogin in the same slot, account switching, late async completion, and process recreation. Reject stale outputs before state publication or any effect.
3. **One effect owner:** map each intent kind to the existing Java/Kotlin executor method and queue. Demonstrate exactly-once dispatch under duplicate callbacks, retry, cancellation, exceptions, and restart; reducer/adapter must not write SQLite, send RPCs, update prefs, or call UI itself.
4. **Real storage behavior:** map each synthetic I06 case to concrete `MessagesStorage` and preference operations. Exercise isolated temporary SQLite/preferences fixtures at each durable boundary, including commit-before-ack, multi-store restore, process death, idempotent retry, reopen, schema/foreign-key invariants and account-slot reuse. Do not reset app data or create another writer.
5. **J07 receipt:** record exact source/build and fixture identity, commands/status, device or emulator, crash injection points, and post-restart observations for the above cases.

## Decision

The current gate document correctly requires I05 parity, I06 real-operation evidence and a J07 crash/restart receipt before reviewing adapter wiring. Until those exist, keep the current Java controller and SQLite owner authoritative. An account slot or stable account ID is not a generation token; if the existing lifecycle cannot provide a reliable generation and serialization point, I07 remains blocked. Do not count this audit or synthetic model tests as implementation completion.

## Sources

- `YUMIGRAM_RUST_BACKLOG.tsv`: I04–I07 and J07 (all `NOT_STARTED`).
- `YUMIGRAM_RUST_MASTERPLAN.md`: §14, Wave 7 domain core and storage planning.
- `docs/rust-migration/domain-adapter-gate.md` and `storage-transaction-oracle.md`.
- `Tools/rust-migration/fixtures/` and `Tools/rust-migration/i05-reducer/`.
- `Tools/rust-migration/storage_model.py` and `test_storage_model.py`.
- `docs/rust-migration/db-process-death-rollback-qa.md`.
