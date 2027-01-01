# J06 — motion and accessibility QA matrix

Status: source-based matrix only. No Android device or instrumentation run is claimed. Scope follows `YUMIOR_DESIGN.md`, `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md`, E03/E04, and existing profile/standard test scripts.

| Surface | Input/state matrix | Expected evidence | Existing coverage / gap |
|---|---|---|---|
| Profile gift orbit touch ownership | down on gift / outside; horizontal drag / vertical list swipe; pointer transfer; UP/CANCEL; visibility loss; collapse/detach | Exactly one owner; parent interception restored; no stuck pressed/spin state; click only for valid tap | `Tools/profile-tests/check_profile_v2_gift_gesture_lifecycle.py`, `check_profile_v2_gift_drag_velocity.py`; synthetic helper/source checks only, not physical touch |
| Gift orbit visual replay | 0/1/many gifts; opening/expanded/collapsed; drag/held; tilt/roll; scroll; RTL; density | Stable gift order, frame coordinates, hit testing and clip agreement; same golden replay | `physics-replay-oracle.md` notes missing full ProfileGiftOrbit Java oracle. Yumior orbit audits target a different engine |
| Reduced motion | preference on/off; enter/leave profile; attach/detach; replacement gift model | No continuous frame loop when reduced; controls still usable; receivers/listeners stop cleanly | `Tools/profile-tests/check_profile_v2_gift_reduced_motion.py`; source wiring audit, not TalkBack/device verification |
| Profile header and cards | LTR/RTL; narrow width; font scale; long localized labels; collapsed/expanded; rotation | No clipped/overlapping content; hit targets and visible state preserved | `check_profile_v2_title_room.py`, `check_profile_v2_location_card.py`, `check_profile_v2_leading_card_order.py`; scripted checks, incomplete locale/device matrix |
| Profile navigation/actions | self/other profile; permissions/hidden data; gift/music/wallet/media routes; back/rotation | Correct enabled/disabled state and route; no accidental state mutation; TalkBack announces controls and state | E02 capability inventory is static; no comprehensive signed-in route/accessibility test in evidence seen |
| Yumior orbit gesture | hit/miss; horizontal/vertical; pointer/cancel; list generation change; reduced motion; RTL | Correct capture, selection and parent unlock; no animation work when reduced, semantic action still works | `Tools/standard-tests/check_yumior_depth_stage.py`, `run_yumior_depth_orbit.sh`; synthetic MotionEvent/View harness; physical gesture and screen-reader run absent |
| Themes, contrast and text | light/dark/custom; RTL; large font; reduced motion; narrow viewport | Visual parity, readable contrast, no clipped controls; labels and state announced | `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` defines checks; receipt for all variants is missing |

## Run receipt required

Before a change can pass J06, record exact source HEAD, APK SHA/package/certificate, device model/API/refresh rate, app flavor, locale/direction, theme, font scale, reduced-motion setting, steps, expected and observed outcome, screen-reader focus/announcement, and failure evidence. Use synthetic profile state. Capture replay coordinates or screenshots only for visual comparisons; screenshots do not prove TalkBack or input ownership.

## Rust migration gate

Keep touch dispatch, accessibility nodes/actions, Android animation scheduling and drawing in Android. A pure geometry candidate may be tested only after the Java oracle covers the same scenarios and measured device traces show a relevant cost. Compare golden numeric projections and UI replay, including hit-test correspondence. Any difference in selectable gift, route, gesture cancellation, reduced-motion behavior, or accessibility announcement fails parity. No candidate should be enabled by default based on source checks alone.

## Environment limits observed in related work

Existing scripts use synthetic Android-independent harnesses. Prior C04/J03 reports record no attached ADB device and no physical-device/instrumentation receipt. Thus this matrix is a test plan, not acceptance evidence.
