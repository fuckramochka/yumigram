# Yumior layered orbit: release acceptance

This is a **device acceptance gate**, not a report that the device tests have
passed. The JVM fixtures operate production navigation, update ownership,
gesture methods and physics using synthetic Android widgets and network
callbacks. They do not prove actual Canvas rendering, touch dispatch or
animation performance on Android.

Use an owner-approved signed test APK or isolated offline test build. Never
delete user data or change unrelated preferences. Record build commit, APK SHA,
Android version, device, refresh rate, available framebuffer/viewport in dp,
language/theme, font scale, screenshots/recording of only synthetic settings.

| Scenario | Actions | Required observation |
|---|---|---|
| Root | Open Yumior, tap, drag/horizontal fling, then pull a category down through threshold | Three distinct categories; only release commits; smooth orbit carries over and selection stays legible. No blank frame, abrupt jump, or duplicated on/off state on category. |
| Functions | Pull Functions down; pull Plugins, AI, Privacy, Notifications and Favorites down separately; return each time | Existing real destination opens, plugins remain ordinary list; AI native settings use shared Yumior controls. No preference written simply by navigation. Return remembers prior selection and level. |
| Visual | Pull Visual down; pull Profile V2 down twice, pull upward once, open Player, Theme and Badges separately | Profile actually toggles on/off from real preference; upward pull does not route or write. Player opens settings, not Spotify preference toggle; Theme/Badges open existing destinations. |
| Styles | From Visual, pull interfaces down; apply each style in sequence, pull active custom down again, pull active Standard, upward preview | Exactly one current style is active; custom repeat returns Standard; active Standard cannot be disabled. Preview alone doesn't edit current style. Return from preview preserves prior scope and selection. |
| Back | ROOT → VISUAL → STYLES, back button then system Back, open/return another group | Every back returns precisely one level. Root Back exits Settings normally. Dedicated visible Back has appropriate parent accessibility description. Search never resurrects a stale hierarchy. |
| Other | Open diagnostics, About, Developer, Backup and History separately; cancel any confirmation | Existing native route/modal appears, no destructive operation or export without explicit normal confirmation; one modal owner only, no old dialog actions after host retirement. |
| Update | Pull Updates down once, quickly repeat, leave and re-enter; verify actual available/no-update/error using controlled QA release service or recorded synthetic fixture | Exactly one manual check per active operation. Bubbles accelerate/stretch during real check. Real update available grants a short ring expansion; no-update decelerates without success burst; error says error (not no-update). Late callback after leave/account change cannot notify old page or disturb new layer. No download/install. Pull up opens normal update settings. |
| Stress | Rapid back/forward, drag a second pointer, gesture cancellation/retreat, rotate screen mid-drag, scroll orbit partly/offscreen, app background/foreground | No action from canceled/mismatched/stale release; no pointer lock, clipped controls, runaway spin or animated offscreen work. Return-to-axis motion still settles after interrupted fling. |
| Accessibility | TalkBack and keyboard focus, reduced motion device and app settings, 320dp/narrow large font 2×, EN/RU/UK/DE and RTL | Visible reachable Previous/Next/Back/actions, clear labels and checked states on actual setting only; no decorative-only typing or missing hits. Motion-disabled mode remains functional without continuous animation or update burst. Text readable and no clipping. |
| Performance | Consistent profile navigation, scroll idle/offscreen, 10-minute app background and repeated stress | Collect frame-time p50/p95/p99, long frames, allocation pressure and CPU/GPU baseline/candidate. Compare on same device and refresh rate; no synthetic counts claimed as FPS/energy improvements. |

## Host commands (JDK 17+)

    bash Tools/standard-tests/run_yumior_depth_orbit.sh
    python Tools/standard-tests/check_yumior_depth_stage.py
    python Tools/standard-tests/check_yumior_depth_orbit_session.py
    python Tools/standard-tests/check_yumior_orbit_update_check.py
    python Tools/check_yumior_hub_modal_owner.py

The first three compile actual production physics/motion/gesture/session and
route/Stage methods; the last two check update and native modal lifecycle.
Run the normal isolated Yumior acceptance suite from YUMIOR_ACCEPTANCE.md as
well. The real-device matrix above remains mandatory; passing host tests does
not equal visual acceptance or Android APK availability.

## Y2 compact hub and complete settings fallback

Repeat the above matrix on Y2 with these additions; where a Y1 navigation row differs, the expanded Y2 hierarchy below takes precedence. These are required
acceptance conditions, not claims of a measured device result.

| Scenario | Acceptance check |
|---|---|
| Mode defaults and controls | A new Yumior owner enters the compact orbit-first hub. The **All settings** action is immediately discoverable, reachable by TalkBack, and opens the same complete stock/native legacy list with its quick cards and pins. Returning to Orbit from All settings preserves the selected child and path. Ordinary Telegram settings outside Yumior are unchanged. |
| Search from Orbit | Open search without typing; show the temporary list/search state without Reset All or section reset controls, not a still-interactive orbit or an inaccessible empty screen. Type a matching query, clear it, close search; inherit neither the previous query nor a forced mode switch. The original orbit path resumes when appropriate. |
| Search from All settings | Search and clear while in All settings; closing search must leave All settings active. Old toolbar events after a page recreation or account switch cannot affect the current mode or search field. |
| Complete fallback | Inspect every pre-existing route (interface, player, favorites, badges, AI, plugins, update, diagnostics, About, backups, history and reset), section resets, pinned controls, plugin search matches, and update/player status. Legacy list mode never deletes data or silently changes enabled settings. |
| Extended hierarchy | Functions exposes plugins, AI, chat behavior, TikTok, privacy and notifications. Visual interfaces has four mutually exclusive styles plus a non-toggle Interface settings route. Other → Data exposes Backup and Reset. Verify actual native routes, safe reset confirmation, preview/no-op rules, correct up/down semantics, Back depth, remembered selection, and owner retirement. Favorites remains reachable through legacy list. |
| Compact geometry | On 320dp/normal-width/landscape and large-font scale 2×, all labels, action surfaces, Back and selector are reachable; no clipping or footer overlap. Reduced motion and accessibility preserve control equivalence. Capture scrolling and rapid rotation; verify only the visible active orbit consumes frames. |
| Update and mode changes | Start a real check from Other, enter All settings or search, then return during or after result. The retired checking presentation must stop, stale result must not affect the new owner, and controls recover. No download/install without a separate action. |

Verify on real approved device/emulator and record run status independently
from source/host regressions.

Additional Y2 host gates (production presentation/owner/callback methods,
actual list grouping and search routing; fake views/accounts only):

    python Tools/standard-tests/check_yumior_presentation_owner.py
    python Tools/check_yumior_search_sections.py
    python Tools/check_yumior_search_rebuild.py
    python Tools/check_yumi_search_dispatch.py

The pure orbit runner additionally exercises the new compact bounds/geometry
regressions and account-scoped presentation state. Native reattachment must
reactivate the current orbit after a RecyclerView scroll; it cannot activate an
old view, hidden search/list, or a previous account. Release and music polling
must be idle when neither a visible release card nor an active visible music
track exists. Verify playback start/reset and view reattachment on the approved
device, and retain the same account-scoped observer lifecycle.

## Y3 rapid layer-to-layer pulls

Repeat ROOT → VISUAL → STYLES and the reverse path with an immediate second
pull on a visible dominant incoming bubble, before the first spring settles.
The incoming bubble must accept the gesture with no snap; release commits its
current-layer action once. A touch on retiring-only geometry, a canceled or
mismatched pointer, a touch begun before the incoming layer is dominant, or an
interrupted host must not commit an action. Blank track must allow parent
scrolling, and reduced motion must still work. Stationary fingers and a pull
below the ordinary threshold must not arm solely because the spring moves.
Test on a real device separately from synthetic timing.

The existing host Stage regression now exercises both transition directions,
rapid chaining, raw screen-dp thresholds, relative opacity, the inverse draw
transform, pointer cancellation and reduced motion. It can reproduce the
original refusal on exact Y2 by setting YUMIOR_STAGE_VIEW_REV to its commit SHA
when the commit is available locally.
