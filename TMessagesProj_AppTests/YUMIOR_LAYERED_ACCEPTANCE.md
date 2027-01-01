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
