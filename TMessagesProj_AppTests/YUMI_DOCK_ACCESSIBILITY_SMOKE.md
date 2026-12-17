# Native Yumi Quick access accessibility smoke test

`YumiDockHubAccessibilityTest` constructs the real quick-access button using
`HomeComposition.createHub`, the same factory used by the main tabs. It uses
an explicit Yumi composition and two in-memory route counters in place of the
authenticated dock and privacy destinations. It needs no username, settings
changes, production test hooks, fake layout, or running Activity. It inspects
a real Android accessibility node, checks whether the button is eligible for
keyboard focus, and dispatches native click and long-click accessibility
actions in LTR/RTL layout directions. It does not claim focus in a detached
window. Actual DPAD focus/traversal, Arabic translation, the open dock sheet,
and TalkBack speech need an Android window/device replay.

Build/install the matching target and instrumentation APKs on an isolated
compatible offline device using [the existing AppTests instructions](STYLE_PICKER_SMOKE.md).
Replace the instrumentation class in that command with
`org.telegram.ui.YumiDockHubAccessibilityTest`; expected: `OK (1 test)`.
Although the view doesn't need a logged-in client, Android still initializes
the target application, so matching signing and app-native ABI requirements
apply. Host API 36 javac checks the test only; it cannot exercise these View
or accessibility APIs.

## Player seekbar (separate instrumentation class)

Run the same signed pair with `-e class org.telegram.ui.YumiSeekBarInputTest`
(API 24+ for ACTION_SET_PROGRESS; the target app may require a newer API).
The test dispatches real Android KeyEvent and MotionEvent objects to production
`YumiSeekBar`. It checks the accessible current range, direct seek routing,
and touch commit vs. cancel when pointer indices reorder and the owner lifts.
It does not control MediaController, play an actual track, or test the spoken
TalkBack output. The mini player has no seekbar: its delayed click route and
the full player's seek gesture identity are separate existing JVM tests.
