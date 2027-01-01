# A08 — dependency readiness

Status: **BLOCKED.** Reviewed against `a08-wave1-integration-checklist.md`, A03/A04/A07 artifacts, and the J05 execution-readiness report. No integration was performed.

## Independent preconditions and current evidence

| Precondition | Required before A08 | Current evidence and blocker |
|---|---|---|
| Frozen source base (A01) | One accepted parent commit/tree and recoverable submodule state for every input patch and receipt. | The A08 checklist records the current checkout SHA, but there is no accepted A01 baseline manifest/receipt. Current shared worktree is dirty; it is not an integration base. |
| Architecture boundary (A03) | A03 reviewed with the route/data/bridge inventories it names (A02, A05 and A06); accepted boundaries attached to the frozen base. | `adr/architecture.md` says “proposed” and explicitly requires review with A02/A05/A06. Backlog A03 remains `NOT_STARTED`; this is a boundary proposal, not an accepted integration decision. |
| Ownership and patch provenance (A04) | Accepted handoff of the file-level map; each D-wave input has one named writer, exact allowed paths, base SHA, patch SHA and independent reviewer. | `OWNERSHIP.md` is a working Wave 0 map and appears untracked. It defines safe coordination rules but does not show an accepted handoff. Backlog A04 remains `NOT_STARTED`. |
| Concrete bridge (A06/B05) | Reviewed concrete ABI declaration and Rust layout, no-op capability symbol linked into the existing runtime, supported-ABI symbol evidence, malformed/version tests, Android load/fallback evidence, and legacy behavior test. | A06 is only a proposed contract and leaves concrete constants/layout to a slice review. `noop-capability-handshake.md` says B05 is not implemented or linked; backlog B05 is `NOT_STARTED`. A07 explicitly blocks implementation until B05 passes. |
| Selector facade (A07) | Reviewed implementation on its own ticket after B05: legacy default, feature-independent flag, exact capability/bounds check, safe status fallback, owner/request generation rejection, and tests showing no user-visible change. | `adr/backend-selector.md` is contract only; it does not implement a selector. Backlog A07 remains `NOT_STARTED`, and its B05 prerequisite is unsatisfied. |
| Wave 1 feature inputs | Exact reviewed D-wave patch set and Java oracle/lifecycle evidence, each based on the same accepted parent and listed by ticket. | D05 says D04 is not implemented and C04 has no device trace. J05 readiness says route/oracle scope is partial and D02 has no execution receipt. No accepted integration patch manifest exists. |
| Independent J05 verdict | D05 lifecycle pass, C06 paired physical-device A/B with objective B06 gain and no material regression, J04 baseline receipts, unchanged UI/data evidence, full candidate build, and smoke against that exact candidate APK. All receipts must share source/tree, fixture and artifact identity. | `j05-wave1-execution-readiness.md` is `NOT RUN / NOT SATISFIED`. It reports no completed D05 receipt, C04/C06 trace or paired result, J04 regression receipt, candidate APK, full build, or smoke. `wave1-independent-gate.md` keeps every required criterion `NOT RUN`. Backlog J05 remains `NOT_STARTED`. |

## Gate order

1. Freeze and accept A01, then complete the A03 review with A02/A05/A06 inputs.
2. Hand off A04 ownership and reserve exact paths and writers.
3. Review the concrete A06 ABI and complete B05 link/load/fallback evidence.
4. Implement and independently review A07 only after B05 passes.
5. Complete and freeze the D-wave implementation/oracle inputs; complete D05, C06 and J04 evidence.
6. Issue J05 from one candidate identity. A plan, source check, unrelated build, or benchmark from another tree cannot substitute.
7. Only then create an isolated A08 worktree at the accepted parent and apply the enumerated reviewed patches.

Until these preconditions pass, A08 remains blocked. In particular, a present untracked design document is not an accepted gate receipt, and the current dirty shared worktree is not a safe candidate worktree.
