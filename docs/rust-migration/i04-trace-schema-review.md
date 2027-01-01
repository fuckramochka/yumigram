# I04 — trace schema and oracle receipt

**Disposition: synthetic-only / NOT VERIFIED.** This review concerns schema identity and the receipt needed for a future Java/Kotlin oracle run. It does not convert candidate JSON expectations into production behavior. No tests were run.

## Identity fields in the candidate schema

The fixture has `account` and `generation` fields on both state and events. In production, `AccountInstance` is cached by an integer account slot (`currentAccount`) and routes to per-slot controllers. `LaunchActivity` changes the selected slot. The source crosswalk did not find a monotonic session generation exposed by the lifecycle owners. `UserConfig.getClientUserId()` is a user identity value and is cleared during logout; it is not a substitute for a session generation. Therefore:

- `acct-a` and similar labels are synthetic aliases, not production account identifiers or evidence that account identity is represented as a string.
- `owner_generation` and event `generation` are candidate-only values until a real lifecycle owner and increment rule are identified.
- A reused slot after logout/login must be reported as a lifecycle sequence. Do not treat the account slot or user ID alone as an epoch.
- Keep any actual account/user identifiers out of receipts. Use synthetic aliases and record only whether the same slot was reused, plus the approved owner token’s provenance if one exists.

`revision`, `event_id`, `flags`, `count`, `pending_effects`, `held`, and `ignored` also remain candidate fields. No production owner contract was identified for contiguous revisions, duplicate event IDs, a generic flag/count state, or `refresh_projection` intent dispatch. Expected JSON values are not Java observations.

## Receipt required for an oracle comparison

Store one receipt per comparison run, with a child result for each trace. The oracle must be the existing Java/Kotlin owner for one named real domain operation; “no owner selected” is an explicit blocked result. Each expected/observed result must distinguish fixture candidate expectation, legacy observation, and Rust candidate observation.

```yaml
receipt_version: 1
run_id: <unique-local-run-id>
started_at_utc: <timestamp>
status: <PASS | FAIL | BLOCKED>
scope:
  domain_operation: <named real operation or BLOCKED>
  legacy_owner_source: <path and method, or BLOCKED>
  legacy_effect_executor: <path, method, queue/thread, or NONE>
  account_identity_source: <owner/API and semantics, or BLOCKED>
  session_generation_source: <owner/API, increment point, and semantics, or NOT AVAILABLE>
identity_safety:
  production_account_data_used: false
  production_account_ids_recorded: false
  synthetic_alias_scheme: <description>
source:
  git_commit: <full commit id>
  working_tree: <clean | dirty; list relevant paths if dirty>
  fixture_path: Tools/rust-migration/fixtures/reducer-events.json
  fixture_sha256: <sha256>
  oracle_source_paths_and_blob_ids: <list>
  rust_candidate_path_and_blob_id: <path and blob id>
environment:
  os_arch: <value>
  jdk: <vendor/version or unavailable>
  rustc_cargo: <versions or unavailable>
commands:
  legacy_oracle: { argv: <array>, exit_code: <integer>, stdout_artifact: <path/hash>, stderr_artifact: <path/hash> }
  rust_candidate: { argv: <array>, exit_code: <integer>, stdout_artifact: <path/hash>, stderr_artifact: <path/hash> }
  differential: { argv: <array>, exit_code: <integer>, report_artifact: <path/hash> }
traces:
  - trace_id: I04-01-ordered-and-duplicate
    input_sha256: <sha256>
    owner_context: <synthetic slot alias and lifecycle sequence>
    fixture_expected: <state/intents/ignored/held, or not applicable>
    legacy_observed: <state/intents/ignored/held/errors>
    rust_observed: <state/intents/ignored/held/errors>
    comparison: <equal | different | not run>
    notes: <difference or boundary>
limitations: <unexecuted cases, source gaps, or none>
```

Required receipt rules:

1. Pin fixture and implementation bytes by SHA/blob identity; do not rely on a mutable branch label alone.
2. Record the real legacy owner and queue/thread used to observe each trace. If an owner is not selected, mark the run `BLOCKED` instead of simulating a Java oracle from the candidate expectations.
3. Capture complete state, ordering, ignored/held outcomes, errors, and effect intents. Compare JSON structurally with deterministic key ordering; do not omit fields that differ.
4. For identity tests, record slot alias and lifecycle sequence (for example `slot-A: logged-in -> logout -> same-slot login -> late callback`). Record a generation value only if it comes from an identified production owner. Never record user IDs or session credentials.
5. Include command arguments and exit codes for the oracle, candidate, and differential runner separately. A candidate-only unit-test pass is not an oracle receipt.
6. For effects, record intent creation, the single legacy executor call, cancellation timing, and whether execution occurred. Until an actual domain and executor are selected, the `refresh_projection` trace remains schema scaffolding only.

## Current blockers

- No production generation source was identified for same-slot logout/login; an integer slot is routing identity, not session generation.
- The six traces use invented operations, state fields, IDs, and revisions, and README marks expected outcomes as candidate-only.
- Existing Rust candidate tests do not consume this JSON, and no shared Java/Rust differential runner exists.
- No selected domain operation or exact legacy effect executor exists for the synthetic intent kind.

## Sources reviewed

- `Tools/rust-migration/fixtures/reducer-events.json` and `fixtures/README.md`.
- `TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java`, `UserConfig.java`, `MessagesController.java`.
- `TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java`.
- `docs/rust-migration/i04-trace-fixture-source-audit.md`, `i07-effect-owner-crosswalk.md`, `i05-reducer-parity-gap-audit.md`.
