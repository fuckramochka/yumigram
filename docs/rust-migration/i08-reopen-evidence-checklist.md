# I08 — reopen evidence checklist for network-change classifier

**Scope:** the only currently identified tiny pure seam, the decision in `EngineHost::setNetwork` (`EngineHost.cpp:100-114`) to ignore a duplicate, update availability/type only, or update and reset sessions. This checklist is not authorization to change networking. Do not run it against production or real account traffic; no networking was performed for this document.

## Reopen only with one of these entry signals

### A. Reproducible correctness defect

- [ ] Name the observed failure and user-visible consequence. A vague “network stability” concern is insufficient.
- [ ] Pin source commit/tree, engine gitlink/revision, ABI/header, APK SHA and device/API/build. Record exact `available`, old/new type, known-state, and ordered call/event trace using synthetic/local fixtures.
- [ ] Show the expected result directly from the current C++ behavior or a source-backed oracle, and preserve a failing reproduction with repeat count and raw sanitized output.
- [ ] Demonstrate that the defect is caused by the pure classification rule, not by Android notification delivery, callback ordering, account lifecycle, engine reconnect behavior, proxy, Doze, or test setup.
- [ ] Establish a correction that only changes the three-way decision. If fixing the defect requires changing effects, callback timing/thread, network policy, transport, session lifecycle or protocol, this classifier slice is not eligible; create a separately reviewed task.

### B. Measured performance hotspot

- [ ] Capture a release-like physical-device trace on a fixed synthetic/local workload and exact APK; identify classifier call count and inclusive/exclusive cost in the actual `ConnectionsManager → EngineHost::setNetwork` path.
- [ ] State units, warmup, repetitions, valid/invalid runs, median/p95 and dispersion or interval. Preserve raw trace/sample paths, source/tree, device/API/build, ABI/flavor, thermal/power state, network fixture and exact APK digest.
- [ ] Predeclare a minimum end-to-end improvement threshold from the applicable performance protocol and include UI/app/network scenario metrics. Source inspection, Rust kernel microbenchmarks, event-frequency guesses and emulator-only timing do not qualify.
- [ ] Show the helper is a material share of the measured cost. If it is negligible, no Rust candidate is opened even if its isolated microbenchmark is faster.

## Exact pure contract before implementing a candidate

Define a source-derived function over `(known, old_available, old_type, new_available, new_type)` returning only:

| Input condition | Legacy result to preserve |
|---|---|
| State known and both availability and type are unchanged | Ignore; do not call engine setters or reset. |
| First report (`known == false`) | Update shared state and call `mt_engine_set_network_available`; do not reset solely for an initially available state. |
| New state is unavailable and differs | Update shared state and call availability setter; do not reset connections. |
| Old state unavailable, new state available | Update shared state, set available and reset connections. |
| Both old and new states are available, type differs | Update shared state, set available and reset connections. |
| Old state available, new state unavailable | Update shared state and set unavailable; do not reset. |
| Both states unavailable, type differs | Update shared state and set unavailable; do not reset. |

The function is only the decision. `EngineHost` retains mutex, mutable state, effect order, deduplication, and calls to the engine. It must not take account/session objects or perform RPCs. Confirm the table against the exact checked-out source before using it as the oracle; this table is not a replacement for that check.

## Differential and owner-preservation gates

- [ ] Implement a table-driven C++ oracle first and compare any Rust helper on all rows above plus exhaustive small-domain combinations and repeated-sequence traces (including repeated equal states and alternating online/offline/type changes).
- [ ] Assert both returned decision and exact effect counts/order. Duplicate inputs must not fan out another reset; state changes must update once; no output may depend on unspecified initial memory.
- [ ] At the host integration seam, test that each owning `ConnectionsManager` receives events on its existing network thread. Verify session owner maps before/after switch, destroy, logout and slot reuse; rejected stale events have no account effect.
- [ ] Include cancellation, proxy-change, pause/sleep/wake and rapid network-switch traces to prove the helper did not capture behavior owned by adjacent logic. The candidate itself must remain synchronous and side-effect-free.
- [ ] Compare against the same source-based expected decision; retain mismatch cases, exact commands, toolchain, fixture hashes and exit statuses. No live sensitive captures.

## Bridge-inclusive benefit gate

- [ ] Measure three classes separately: (1) pure kernel, (2) bridge-inclusive classifier call including conversion/dispatch/validation, and (3) full scenario through effect dispatch and reconnect observation. Do not add stage percentiles to estimate a whole-scenario percentile.
- [ ] Use the same frozen candidate/baseline source, device, build profile and synthetic/local event workload with AB/BA order. Preserve raw samples and invalidated runs; report valid counts, median, p95, p99 where sample size supports it, and dispersion/interval.
- [ ] Show the full scenario exceeds the predeclared acceptance threshold beyond measurement noise and has no correctness, allocation, latency-tail, reconnect, account-isolation, or battery regression.
- [ ] If C++ extraction or an existing Java/native path meets the threshold with less bridge cost, retain that implementation and close the Rust proposal as no-op.

## Wave 8 rollout blockers

Before any rollout, attach the pinned upstream MTProto engine audit and its unchanged required tests; authorized controlled-device flows for offline/online, quick switch, Wi-Fi/cellular handoff, process death/resume, login/logout, media DC and network drop; retry/cancel/idempotence/proxy evidence; supported ABI/build checks; rollback route; and independent security review. Use disposable authorized accounts and local/synthetic fixtures only. A passing pure classifier test cannot satisfy these integration gates.

## Decision rule

- **No entry signal:** keep `EngineHost::setNetwork` in C++; do not start a Rust slice.
- **Defect only, no measured benefit:** fix/test the classifier in C++ and leave Rust closed.
- **Kernel win but no bridge-inclusive/end-to-end win:** close Rust slice as no-op; keep C++ authoritative.
- **All evidence above passes:** submit a separate owner-reviewed, feature-scoped proposal. This checklist alone does not approve ABI changes, default selection, a transport change, or rollout.

## Source references

`TMessagesProj/jni/tgnet/EngineHost.cpp:100-114`; `ConnectionsManagerEngine.cpp:733`; `EngineHost.cpp:83-157`; `tgnet/ENGINE.md`; `docs/rust-migration/i08-no-slice-crosswalk.md`; `docs/rust-migration/i09-push-reconnect-device-qa.md`; `YUMIGRAM_RUST_MASTERPLAN.md` §15; `docs/rust-migration/PERFORMANCE.md` / C01.
