# Yumior native acceptance

Host tests are not Android rendering. These additional acceptance checks are
intended to exercise actual settings components inside the isolated Android
test application; they do not log in, read a user's accounts, change real
settings, open network services, or exercise a production install.

## Device matrix

Use a disposable, offline .web.pickerqa target only, with the corresponding
runner from the same build. Start with the existing verified emulator/ABI/
signer/network setup in [STYLE_PICKER_SMOKE.md](STYLE_PICKER_SMOKE.md).
Do not install or re-sign this pair over a user's ordinary Yumigram.

The Yumior suite is designed to cover:

- Native choice, radio and switch controls: actual Android measuring and
  accessibility state for narrow phones, large font scale and RTL.
- Native form and modal actions: actual footer and option geometry, reachable
  controls in constrained windows, real focus and disabled semantics.
- Native grouped rows: actual first/middle/last rendering and reuse, titles,
  descriptions, checked semantics and text wrapping.
- Opaque toolbar/physical content viewport: safe top and bottom edges,
  adaptive native layout rather than a decorative seam. The isolated header
  test explicitly switches Telegram's in-memory RTL layout flag (restored in
  finally), ensuring the scrollbar really changes edges; no language is saved.
- Honest update state: real status view, unknown/known/paused/error states,
  stable progress geometry, and independent synthetic UI data.

Each test class must explicitly check the isolated target ID before interacting
with views. The component tests do not prove signed-in navigation, TalkBack
utterances, GPU rendering, keyboard behavior at every device size, or long-term
performance. An actual Android execution result, not the existence of these
sources or passing host tests, is required before declaring visual acceptance.

## Run the explicit native suite

With the SDK/NDK, matching system image and approved disposable offline emulator
setup already available, select the dedicated suite through the same safety
harness used by the picker tests:

    ANDROID_HOME=/path/to/sdk Tools/android-smoke/run_picker_app_tests.sh \
      --new-offline-avd 'system-images;android-36;google_apis;arm64-v8a' --yumior

On supported Linux x86_64 with the existing local Docker builder and KVM:

    ANDROID_HOME=/path/to/host/sdk Tools/android-smoke/run_picker_app_tests.sh \
      --new-offline-avd 'system-images;android-30;google_apis;x86_64' \
      --docker-builder yumigram-builder --yumior

The explicit allowlist runs eighteen test methods in fourteen native Yumior test
classes; the runner must report OK (18 tests). With no --yumior option the
existing seven-case picker suite is unchanged. This mode refuses legacy
render capture; no screenshots are exported. This is a test operator
command, not authorization to use a user's physical phone, start a hosted
workflow, or publish an APK.

## Manual phone acceptance (owner-approved test APK)

Run the isolated suite first. On a separately approved signed APK, collect
screenshots or short recordings of the **running Android application**, not
preview boards or rendered mockups. Record the exact build SHA and APK/version,
device/Android, viewport width in dp (or resolution and display density), font
scale, theme/accent, app language and orientation.

Use the normal phone viewport and the narrowest practical display/large-font
combination (320 dp and 2× when available). Sweep Ukrainian, English, Russian
and German at the normal viewport; repeat the longest labels at the narrow
viewport. Check light, dark and a custom accent. Check landscape/tablet only on
available approved hardware; mark anything unavailable untested.

| Capture | Actual screen or interaction | Acceptance criterion |
| --- | --- | --- |
| A | Yumior hub at the very top, before scrolling | Full logo/title; opaque toolbar and first content never overlap. Hub hero has 14 dp breathing room; detail viewport has 8 dp top padding. No decorative seam, gradient or crop. |
| B | Same hub scrolled to system rows, then return to top | Native scrollbar feedback; top and bottom reserves remain usable. Changing genuine update/music status must not move otherwise unchanged rows. |
| C | Appearance controls, style preview, then cancel/apply | Verify full-row click and checked/disabled state. Preview alone never applies the style. Yumior custom targets are at least 48 dp; normal text contrast ≥4.5:1, non-text control contrast ≥3:1. |
| D | Narrow/large-font and longest translated settings labels | No clipped text or inaccessible controls; controls wrap or scroll. No duplicate labels/buttons or invented status. |
| E | Same settings composition in light, dark and custom accent | Contrast and legibility maintained; coherent reusable controls, no new decorative gradients or glows. |
| F | Native search open, result reveal, back, view rebuild | Highlight the correct live row, preserve the toolbar boundary. A rebuilt closed search has no hidden filter; saved filters/favorites remain. |
| G | Form with keyboard visible, then cancel and review | All intended controls/actions reachable; only one modal at a time; canceled/retired forms do not save. Use synthetic profile text, never credentials or a real API-key save. |
| H | Lyrics player, plus 10–15 seconds across two line changes | No redundant default lyric-offset/codec/EQ chips; existing legitimate advanced controls stay accessible. Smooth spring motion and no abrupt jumping; verify reduced motion separately. Use only an ordinary user-provided or authorized local test track, without sharing its audio. |

Also open all six built-in detail pages. Use actual release/diagnostic state,
not forced failures or fabricated progress. Verify TalkBack labels/check
state where available, and never delete the existing app or stored user data
to run acceptance. Test only preferences the owner is comfortable changing.

Keep private chats, contacts, tokens, track metadata and other personal data
out of shared captures. If a capture identifies an issue, record the exact
steps and which criteria failed. If a scenario was not run, report it as
untested; unrun instrumentations or source checks do not establish visual
quality, real-device performance, or a 1:1 appearance match.
