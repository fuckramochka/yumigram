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
  adaptive native layout rather than a decorative seam.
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

The explicit allowlist runs six test methods in five native Yumior test
classes; the runner must report OK (6 tests). With no --yumior option the
existing seven-case picker suite is unchanged. This mode refuses legacy
render capture; no screenshots are exported. This is a test operator
command, not authorization to use a user's physical phone, start a hosted
workflow, or publish an APK.

## Manual phone acceptance (owner-approved test APK)

When testing a signed, separately approved Yumigram build:

1. Open Yumior settings at the top and while scrolling. Check the complete
   banner, native toolbar, no overlapped content, no layout shift as real
   update/music state changes.
2. Try each actual style preview; make sure previewing does not apply the
   setting until its real confirmation. Test only settings values you are
   comfortable changing.
3. Check normal font and large system font, light/dark/custom accent, and all
   four app locales; look for clipped strings or unreachable buttons.
4. Navigate every subpage, search for a valid setting and confirm highlight
   targets the correct live row. Check back/cancel, a secondary confirmation,
   and the keyboard on form input without entering sensitive credentials.
5. Confirm native scroll feedback, TalkBack labels/check state if available,
   and reduced motion; no decorative or fabricated live indicators.
6. Check release/diagnostic pages using real available status, not fabricated
   metrics or forced connection failures. Never delete the existing app or
   archived user data merely to run a visual test.

Report a screenshot or screen recording of the exact observed issue, device
resolution/font/theme, build SHA, and steps. Keep private messages, tokens,
contacts and other personal data out of QA captures.
