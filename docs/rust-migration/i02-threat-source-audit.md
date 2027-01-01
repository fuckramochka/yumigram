# I02 source freshness audit

Scope: spot-check the threat model against current account, preference, UI callback, and JNI-facing source. Static only; no runtime, device, or account data used.

## Corrections and limits

- `MessagesController.performLogout` has an ordering nuance. For `type == 1`, push unregister and `SimBindController.beforeLogout` / server logout are started, while `UserConfig.clearConfig()`, preference cleanup, `appDidLogout`, storage cleanup, and controller cleanup continue synchronously. The `ConnectionsManager.cleanup(false)` call is inside the server response callback. Do not describe this branch as draining all in-flight work before account state is cleared. Other types call connection cleanup synchronously, with the `type == 2` preserve flag (`MessagesController.java:14427–14484`).
- `SharedPrefsHelper.cleanupAccount(account)` only removes `confirm_shown_<slot>_*` entries from the `webview_bots` preferences. It is not a general account preference/cache cleanup proof (`SharedPrefsHelper.java:6–36`). The threat model already cautions that other stores need separate inventory.
- The inspected Yumigram callback checks bind account and client user ID, and some flows also use a local request/UI generation. They do not establish a shared monotonic per-account generation across login, logout, process restore, or native callbacks. Examples: diagnostics `YumiDiagnosticsActivity.java:363–427`; interface settings `YumiInterfaceSettingsActivity.java:551–566, 2147–2150`; settings callbacks `YumiSettingsActivity.java:154, 208–216`.
- `UserConfig.getClientUserId()` is a synchronized read of the current `currentUser.id`; it is an owner check, not a generation token (`UserConfig.java:243–247`). `MAX_ACCOUNT_COUNT` remains 4 and `selectedAccount` remains global (`UserConfig.java:26–28`).
- Some native/request-specific callbacks carry their own integer generation (for example captcha), but this does not prove a general Rust/JNI account-generation contract (`ConnectionsManager.java:1020, 1445–1446`).

## Disposition

The I02 design invariants remain appropriate, but the current source does not supply the requested shared owner-generation validation or teardown/drain guarantee. Keep I02 **static / not a security clearance**; retain the logout/relogin, stale callback, slot-reuse, and exact-artifact device gates. No application code changed.
