# Yumior: layered living orbit

This branch starts at the signed T32 source (`c350160e9194215f36eabc895b7c34a916b4791c`). It is independent of the Rust work in `optimization`. Keep normal Telegram settings, existing searchable/pinned rows, real account ownership and existing actions intact; the orbit is an alternative navigation layer over those actions.

## Interaction contract

- At the first level, choose a category instead of exposing individual switches: Functions, Visual, Other. A horizontal drag rotates the existing orbit; a tap selects and names a bubble. Pulling a category down and releasing enters it. A native Back action returns exactly one level, preserving the previous selection. No irreversible operation occurs on drag alone.
- Functions opens existing features; Plugins uses the existing plugin list, AI the native AI settings. Other supported functionality may be grouped here without creating new, unconnected switches.
- Visual: pull Profile V2 down to toggle its actual setting; pulling it up does nothing. Pull Interfaces down to open its nested style orbit. Pull a style down to select it, or pull an active custom style down again to return to standard; there is always exactly one actual style. Pull up for a preview when supported. Pull Player down to open its real settings. Other appearance controls route or toggle according to their actual type.
- Other: Updates, diagnostics/debug, about, developer settings. Updates invokes the existing manual update check. A pending check accelerates the live orbit, with a bounded stretch; a real available update can play a restrained expanding-ring result, and a no-update/error stops acceleration and shows the actual outcome. Do not fake an update, create an automatic install, or hide an error as “up to date”. If the view leaves its owner, retire its visual callback.
- Real state only: route bubbles are not on/off switches. Accessible action buttons offer the same operations as the gestures. Preserve ordinary settings outside the orbit; no fake status, no decorative accents added to imply functionality. Respect system and app reduced motion.

## Acceptance

1. Enter each category; drag down, tap, cancel, drag back before release, and rapid repeat gestures. Confirm one committed action, no duplicate navigation, no wrong item on layer replacement, no stale account action.
2. Back traverses style → visual → root, remembers the appropriate selection; closing and returning to a regular settings page restores the layer safely. Hardware Back should not create a second stack or pop two levels.
3. Profile V2 down toggles the real preference and immediately reflects it; up does not toggle or open a page. Interface selection remains exclusive and reflects actual persisted state, including standard fallback. Player, plugins, AI, diagnostics, developer settings and about open the existing real routes.
4. Check successful-available, current/no-update, offline/error, duplicate requests, leave/return and account switch. Verify no false results or stale UI, real update behavior remains unchanged.
5. Layer transitions use native motion and original Depth physics, not abrupt geometry swaps. Test small width, landscape, RTL, larger font, dark/light palettes, TalkBack, reduced motion. Hold, drag, spin, interrupt and back quickly; verify stable touch identity and no invisible frame loop after detach.
6. Record source/host checks, scoped Android compilation, full Gradle APK build, and real Android device acceptance separately. Do not claim a native UX verified by a host test alone.
