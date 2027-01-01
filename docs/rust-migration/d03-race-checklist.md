# D03 — deterministic worker race checklist

**Status: NOT RUN.** This is a proposed deterministic checklist, cross-checked against `d03-worker-contract-source-audit.md` and the D03 worker/snapshot designs. No worker implementation, instrumentation, or runtime tests exist in this evidence.

| Case | Deterministic setup | Required result | Current source/design boundary |
|---|---|---|---|
| Stale query | Hold projection for query revision N; submit N+1; deliver N last. | N is discarded; only N+1 changes rows/loading state. | Current query projection is synchronous; `Loads` tracks list loads, not query revisions. |
| Group/query overlap | Hold a grouped projection; clear group or change query before delivery. | Old group/query result cannot replace the newer view. | Group and search currently read mutable dialog state in `filter()`. |
| List replacement | Start list A; hold callback; start list B; deliver A after B. | A cannot publish entries or clear B's loading indicator. | Existing list token gates callback application; no runtime receipt. |
| Stop/restart | Start load; stop dialog; restart same instance and start a new load; deliver old result after restart. | Old generation is rejected even though dialog is started again. | `Loads.stop()` increments version; work is invalidated, not cancelled. |
| Dismiss/reopen | Hold result from dialog instance A; dismiss; open instance B; deliver A. | A performs no UI mutation and B receives only its own result. | Controller callbacks close over the dialog; retention/cancellation behavior is not measured. |
| Account/user swap | Hold account A work; clear/switch/reuse account slot for user B; deliver A. | No A rows or metadata are applied to B. | Controller `isCurrent` guards collection delivery; a worker result still needs owner generation validation on UI. |
| Callback executor | Exercise cache-only inline, local-favorites IO→UI, and storage IO→UI branches. | All callback UI mutations occur on main; contract is explicit for every branch. | Current callback interface does not enforce an executor; behavior is branch-dependent. |
| Worker failure/rejection | Force projection exception and executor rejection with a current request. | Legacy/UI state recovers; no stuck spinner or partial row swap. | Failure policy is a design requirement, not verified behavior. |

For each runnable case, record request IDs, account/user and list generations, callback thread, accepted/rejected reason, row identity/order, and visible loading state. Keep metadata capture, `MessageObject`, preference, `View`, `DiffUtil`, and adapter access on the established owner thread until a measured and parity-tested immutable boundary is approved. Run only after D02 oracle and C04 baseline are available; tie receipts to the exact candidate APK and D05 matrix.
