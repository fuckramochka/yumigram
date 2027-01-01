# I07 — domain adapter gate (blocked; no wiring)

**Verdict: BLOCKED / NOT APPROVED.** This report records the current gate state and the evidence needed to reopen it. It is not an adapter design approval, production parity result, or authorization to change application wiring. No application code or runtime route was changed for I07.

## Required boundary

I07 depends on I06 and J07. The adapter may pass immutable input and a captured owner token into a pure reducer, then return a candidate state and effect intents. A single existing Java/Kotlin owner remains responsible for all externally visible effects, including `MessagesStorage`/SQLite writes, network requests, UI callbacks, and preference updates. The reducer or adapter must not execute effects, start a second writer, or replay an intent through a shadow path.

The required flow is:

```text
existing account/domain owner
  -> capture account slot + session generation + owner/request token
  -> snapshot input for pure reducer
  -> candidate state + intents (no side effects)
  -> validate owner token while still on the authoritative owner queue
  -> existing owner applies accepted state/effects exactly once
```

The generation must be issued and advanced by the existing account/session lifecycle owner. A stable account ID or reusable account slot alone is insufficient. The same-slot logout/relogin case must produce a distinct generation, and a stale result must be rejected before it can mutate state or execute any intent. No parallel Rust account/session owner may be invented for this adapter.

## Current evidence

| Input | What exists | What it does not establish |
| --- | --- | --- |
| I04 `Tools/rust-migration/fixtures/reducer-events.json` and `fixtures/README.md` | Six synthetic traces describe duplicate/order/gap, owner-generation, and cancellation candidate behavior. | The README explicitly says these are candidate expectations. There is no derived Java reference trace or differential runner proving current behavior. |
| I05 `Tools/rust-migration/i05-reducer/src/lib.rs` | A standalone pure Rust reducer has synthetic unit cases. It returns pending intents and contains no storage, network, UI, or executor. | It is not connected to the app; it does not prove Java parity, lifecycle ownership, or exactly-once execution. Its reducer-local `seen`/`held` state is not durable evidence. |
| I06 `Tools/rust-migration/storage_model.py`, `test_storage_model.py`, and `docs/rust-migration/storage-transaction-oracle.md` | A tiny synthetic in-memory transaction model and four tests cover candidate expectations. The doc notes `MessagesStorage` is authoritative and identifies schema version 188/WAL based on A05. | This is not SQLite, not an app storage test, and not proof of commit/retry/crash atomicity or cross-store restore behavior. The doc itself calls for mapping to real operations and forced-termination tests. |
| J07 backlog row | J07 is listed as `NOT_STARTED`, requiring DB/process-death rollback QA and crash/restart fixtures. | No J07 pass evidence or actual app crash/restart receipt is present in the reviewed I04–I06 artifacts. |

Backlog I04–I07 and J07 are all currently marked `NOT_STARTED`. Thus the artifacts are useful candidate scaffolding, but none should be counted as a passed prerequisite.

## Exact evidence missing

1. **Java oracle and parity:** identify the precise existing Java/Kotlin owner methods and derive traces from their behavior for every I04 case. Add a runner that compares legacy and candidate state, ordering, held/gap handling, cancellation, errors, and emitted intent list over the same input. Include negative and boundary cases, not just the hand-authored expected values.
2. **Single effect executor:** document the exact owner queue and executor method for each intent kind. Show that candidate evaluation itself cannot call an effect API, and prove accepted intents reach the legacy executor once only. Include duplicate callback/retry, cancellation boundary, exception, and process-restart behavior. There must be no parallel Rust/native or adapter-side executor and no shadow execution of effects.
3. **Authoritative account-generation source:** name the existing lifecycle owner/API that allocates and increments the session generation, show where it is captured and checked, and establish its threading/serialization rules. Demonstrate logout, login into the same account slot, and late completion from the retired session; prove rejection happens before state publication and effect execution. Confirm account-switch races and process recreation behavior.
4. **I06-to-real-storage mapping:** map each synthetic transaction/restart case to the actual `MessagesStorage` and preference operations involved. Run isolated temporary SQLite/preferences fixtures against those operations, force termination at each durable boundary, and record recovery/reopen/retry results. Include idempotence, account-slot reuse, rollback/downgrade behavior, and schema/foreign-key invariants without resetting application data.
5. **J07 QA receipt:** provide exact build/source identity, commands and exit status, fixture identity, device/emulator and app version, injected crash points, observed post-restart state, and limitations. Host-only reducer tests cannot satisfy this item.
6. **Adapter contract and review:** only after the above, specify immutable bounded inputs/outputs, owner token fields, generation validation point, error handling, cancellation, and the one call site that hands intents back to the existing owner. Review this against A06’s versioned bridge/ownership/bounds/error requirements and the relevant storage contract. No production route should be switched during this gate report.

## Reopen criteria

I07 can be reconsidered only after I05 parity is evidenced against the Java oracle, I06 is mapped and exercised against isolated real storage operations, and J07 has a concrete crash/restart QA receipt. The review must then verify all effects are executed by one existing legacy owner and that stale account generations cannot publish state or cause effects. If the existing owner cannot supply a reliable generation token or serialized execution point, keep the Java controller path and leave I07 blocked.

## Sources reviewed

- `YUMIGRAM_RUST_MASTERPLAN.md`, §14 (Wave 7 domain core and storage planning)
- `YUMIGRAM_RUST_BACKLOG.tsv`, I04–I07 and J07
- `Tools/rust-migration/fixtures/README.md`, `reducer-events.json`
- `Tools/rust-migration/i05-reducer/src/lib.rs`
- `Tools/rust-migration/storage_model.py`, `test_storage_model.py`
- `docs/rust-migration/storage-transaction-oracle.md`
