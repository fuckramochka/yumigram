# Profile V2 device QA (opt-in, not yet run)

## Pinned source and limitations

- Master baseline: `7b016996606d51d8fb7d7da9a63f64ca88bec429`.
- R4 combined patch: `2c0e4d1bb9665fea68ef6e532963311f4b0894f36780eb48eadbb3df72afe1d1`.
- Requires R5's real `ProfileActionsView.refreshProfileV2Language()` (reviewed in staged round5 source) and retained profile language refresh.
- Test source `TMessagesProj_AppTests/src/androidTest/java/org/telegram/ui/ProfileV2LanguageActionTest.java` is compile-oriented, syntax-parsed only. No Android SDK, ADB or emulator was available here.
- It exercises actual production Android action-view drawing, virtual accessibility nodes, available-action count, captured (not networked) action callbacks, real bundled locale load, global locale notification, retained/recreated view and mute state. It uses the existing attached test-window host; its observer forwards the real broadcast to the real component. It does **not** prove ProfileActivity's full retained-screen callback, all translated strings, real profile rendering, backend permission checks or account switching.
- Synthetic TLRPC users exist only in test memory. Never set UserConfig.currentUser, insert fake users into controllers/storage, impersonate a session, or start production ProfileActivity signed-out. Its `onFragmentCreate` returns false without a controller user, otherwise invokes `loadFullUser`, and for self invokes `loadUserInfo(getUserConfig().getCurrentUser(), ...)`. Real self V2 intentionally hides the action strip in `updateActionsPosition`; a synthetic strip is not a self-profile test.

## Run isolated Android instrumentation

1. Use approved disposable local **ARM64** Android emulator, no accounts or personal data, fresh isolated app ID `me.yumigram.app.web.pickerqa`, networking disabled. Do not install the test APK over the normal client. Keep existing emulator/ABI/network checks in `Tools/android-smoke/run_picker_app_tests.sh`; do not weaken them.
2. From the exact combined checkout plus this test, use the existing SDK36/NDK27.2.12479018/CMake3.22.1/JDK17 and dependency setup. Build the opt-in target/runner pair using the repo helper. Use an empty output directory; source mode is checkout (normal) or approved snapshot if the existing operator guard permits it.

       out=$(mktemp -d)
       bash Tools/android-smoke/build_picker_app_tests_pair.sh "$out"

3. The existing CI smoke allowlist deliberately remains untouched. For the opt-in test only, authorized local test operator may use the already validated disposable guest. Follow all existing runner package, guest ABI, bridge and networking checks. Only in an isolated guest with neither package installed, install the pair from the helper. Verify `pm list instrumentation` says exact runner and target, not normal production client. Run the single class:

       adb -s "$SERIAL" shell am instrument -w -r \
         -e class org.telegram.ui.ProfileV2LanguageActionTest \
         me.yumigram.app.web.pickerqa.test/androidx.test.runner.AndroidJUnitRunner

   If an ARM bridge target is used, follow the existing ABI-specific install path instead, not ad hoc commands. Expected result **OK (1 test)**. Test itself requires the exact isolated app package, zero activated accounts and existing offline-only bundled-language guard for all four locales and restoration locale. It restores original global language in `finally`, uses override=false/init=true, and never attempts login or real-user requests. If preflight fails, abort rather than disabling the guard.
4. Preserve test output, exact combined commit/build identity and APK SHA256; retain screenshot/failure logs if useful. Destroy disposable guest at end.

## Test matrix: full screen requires separate authorized test accounts

Do **not** sign in under an invented user or use another person's real credentials or profile media. If dedicated consenting test accounts are unavailable, report these checks as **not executed**. Use two isolated test accounts A/B with synthetic public profile fields and permitted test photo/video/documents, never other users' private data. Confirm exact APK SHA and build ID first.

| Step | Route/fixture | Observable pass criterion |
|---|---|---|
| 1 | A own profile (Settings → own user profile, Profile V2 enabled) | Own edit actions, no other-user action strip or leftover blank gap; name/status/avatar aligned. Open/close edit menu. |
| 2 | A views B from chat header | Message/Search according to integrated action policy, mute, More; Call/Video only when allowed. No duplicate buttons, each accessibility label and hit bounds match displayed action. Do not initiate real calls or sends. |
| 3 | A views B from non-chat search route | Message action (if policy differs) matches route; return preserves correct dialog and row position. |
| 4 | Use one global Language selector: EN→UK→RU→DE→EN, from each profile, warm cached rows before switching | Both standard Telegram and Yumi navigation labels follow selected language; profile menu, status, card labels, More, mute/unmute all update after return/reopen. Names, @username, bio and phone values are not translated or replaced. |
| 5 | Keep other-profile rows cached offscreen; change locale then scroll across old cells | No stale language in recycled rows/cached labels; long translations wrap rather than truncate or overlap QR/chevrons. |
| 6 | View B as A, switch to B and open B own profile, then back to A and B's profile | No stale account data/actions; same peer identity does not imply same viewer account; self other distinction remains. |
| 7 | Repeat with blank/long bio, no/public username, phone hidden, no avatar, contact vs not, call unavailable | No empty dead rows; no incorrect Add Contact action; no clipped labels or stale row after profile edit. Return preserves top visible logical row. |
| 8 | Profile menu and notification picker open/close, toggle test muting and animation preference | Selected More or mute menu ink highlight clears on dismissal; only current state icon/text, no stuck dim/animation. |
| 9 | Portrait 320/360/402dp, tablet 706+dp, font scale 100% and 200%, RTL if fixture locale available | No card overflow, mirrored hit targets, no stale retained-cell gravity; self/other visually coherent. Portrait/landscape rotate, gallery pull/open/reopen and media tabs remain functional, no jump or ghost action. |
| 10 | Android process restart on EN/UK/RU/DE plus TalkBack | Persisted language restored, profile UI same current language, no unsupported action node, labels match visual; no new crashes/ANRs. |

Capture screenshots for own/other on EN/UK/RU/DE + 320dp/200% + wide/RTL, record expected/actual and exact steps. Compare with pinned official iOS layout references; do not report visual parity solely from host or component tests.

## Source localization gap (R4 inspection)

Exact XML entries in `TMessagesProj/src/main/res/values[-{uk,ru,de}]/strings.xml`:

| Key | EN | UK | RU | DE |
|---|---|---|---|---|
| ProfileActionsMessage | Message | missing | missing | missing |
| ProfileActionsCall | Call | missing | missing | missing |
| ProfileActionsVideo | Video | missing | missing | missing |
| ProfileButtonMute | Mute | missing | missing | missing |
| ProfileButtonUnmute | Unmute | missing | missing | missing |
| YumiProfileMore | More | Ще | Ещё | Mehr |

The production built-in locale policy merges EN defaults then locale overrides. Thus the five stock keys may stay English despite a correct live rebind. The instrumentation checks exact More translations and reads other expected labels through production LocaleController so it verifies relabeling without falsely asserting localization completeness. Full-screen QA must fail untranslated visible labels and record missing keys separately. Before release, add the missing verified translations and check packaged localization binaries; don't confuse a passing view test with complete four-language parity.
