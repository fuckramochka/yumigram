# I02 — account/owner threat model

Status: static source review on `optimization` at `c350160e9`; no real account data, credentials, or signing material inspected. No runtime or device test was performed. This is a threat model and evidence map, not a security approval.

## Assets and trust boundaries

- Account identity/session state: `UserConfig` and per-account controller/storage instances. `UserConfig.MAX_ACCOUNT_COUNT` is 4; `selectedAccount` is persisted in account-0's legacy `userconfing` preferences (`TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java`, fields and `getPreferences()`).
- Account-owned local data: `MessagesStorage`, `SharedPrefsHelper`, wallet storage, cached media, and account-specific controllers. `MessagesController.performLogout` calls `SharedPrefsHelper.cleanupAccount(currentAccount)`, wallet wipe for the explicit logout type, storage cleanup, and controller cleanup (`.../MessagesController.java:14417–14484`). Do not infer that every cache or plugin store is covered without its own inventory.
- Rust/native boundary: `EngineHost` and existing Rust MTProto engine are already part of the native client (see `inventory-existing-rust.md`). Rust work must receive an explicit account/owner context and must not create a second transport/session owner.
- UI and async callbacks are untrusted with respect to freshness: a callback captured for account A may run after account switch, logout, fragment destruction, or replacement login.

## Threat scenarios and controls evidenced in source

| Scenario | Impact | Existing evidence/control | Remaining risk / required gate |
|---|---|---|---|
| Account switch while async work is pending | Data from A appears in B's UI or a mutation is applied to the wrong account | Several Yumigram screens capture account and owner IDs and recheck them before callback/UI updates. Examples: `YumiSettingsActivity.isSettingsAccountCurrent` and backup request ownership; `YumiInterfaceSettingsActivity` owner/account checks; `YumiDiagnosticsActivity` request checks. | These are local patterns, not a global guarantee. New Rust requests need immutable `(account, owner_id, generation)` tickets and must reject stale completions before UI or side effects. Audit every callback path. |
| Logout with pending native/async work | Stale work writes after cleanup or accesses a cleared session | `MessagesController.performLogout` cleans connection manager, clears config, cleans account prefs/storage/controllers, and posts `appDidLogout`. | No repository-wide proof that all callbacks, Rust tasks, file writes, and observers are cancelled/drained before teardown. Add synthetic logout/cancel/relogin tests and verify idempotent cleanup. |
| Slot reuse after logout/login | Old work for account slot N is accepted for a different user now occupying N | Some paths pair account slot with `getClientUserId()` owner (e.g. settings and diagnostics); `UserConfig` exposes current user ID. | Slot number alone is insufficient. Use owner ID plus monotonically increasing per-slot generation; increment on logout, login, switch/rebind, and process restore as appropriate. Check again at effect commit. |
| Process death during save/operation | Partial state, duplicate effect, stale in-memory assumptions after restart | `UserConfig.saveConfig` writes via `SharedPreferences.Editor.apply`; `MessagesStorage` has cleanup and persistence paths. | This review did not establish atomic ordering across preferences, SQLite, native engine state, or external side effects. Do not move storage writes into Rust until transaction/crash fixtures and rollback tests prove parity. |
| Cross-account preference/cache access | Account A's settings/data leak into B or B mutates A's state | `UserConfig` uses per-account instances and account-0 global selected-account preference; logout calls account cleanup helper. | Need complete key/namespace ownership map (A05 follow-up), especially global-vs-account keys and plugin/native caches. Every new key must declare scope and migration/rollback behavior. |
| Callback after view/owner replacement | Wrong profile, settings, or diagnostic result rendered after navigation | Existing generation and owner guards are present in `YumiSettingsActivity`, `YumiInterfaceSettingsActivity`, diagnostics, and update flows. | Coverage is uneven; native callbacks must not retain Android objects or assume UI lifetime. Require cancellation token, bounded input/output, owner revalidation, and main-thread dispatch at adapter boundary. |
| Logout side effects / session cleanup mismatch | Remaining credentials, push registration or wallet data survive unexpectedly; or unrelated account state is removed | `performLogout` distinguishes logout types; type 1 wipes wallet for `(account, userId)`, unregisters push and requests server logout; other types clean connections differently. Selected account may move to another active account. | Do not simplify or reorder these branches. Verify every logout type against synthetic multi-account fixtures and confirm cleanup is scoped to the target owner. |

## Rust migration invariants

1. Every async operation carries `account_slot`, stable `owner_user_id`, and `owner_generation`; validate all three before reading account data, returning results, or committing effects.
2. Account-scoped data is namespaced by the full owner context, never by selected-account global state alone. Global configuration is explicitly classified and cannot silently become account-scoped (or vice versa).
3. A stale completion is discarded without UI update or side effect. Cancellation is best-effort; generation validation is authoritative.
4. Rust owns pure deterministic computation only until an approved adapter proves lifetime, bounds, panic/error mapping, and single-writer ownership. Android/legacy code remains the sole executor of external effects and database transactions.
5. Logout, account switch, process death, and slot reuse are first-class test transitions. No real account fixture may be used.
6. Rollback never clears session or settings state. Existing `userconfing` spelling and current data namespaces remain intact unless a separately reviewed migration proves upgrade and downgrade compatibility.

## Required evidence still missing

- Full preference, file-cache, plugin, wallet, and native-state ownership map; current `DATA_CONTRACT.md` is a static partial inventory.
- Deterministic synthetic tests for account A → switch to B → stale callback, logout → late callback, logout/login into reused slot, process death during write, and repeated cleanup.
- Audit that all account-mutating callsites validate owner generation at the point of effect, including C/JNI/Rust callbacks.
- Physical-device verification of account switching and logout, plus exact build/artifact identity for the candidate.

Until those gates pass, this report supports design constraints only; it does not establish that cross-account races are absent.
