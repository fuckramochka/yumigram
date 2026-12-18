# Built-in Actions updater regressions

Run `bash Tools/updater-tests/run.sh` on JDK 17 for the exact version policy,
bounded SHA-256 rechecks, and the real updater screen's attempt/result methods
using synthetic files and a fake handoff.

Run `bash Tools/updater-tests/run-android-handoff.sh` with the same offline
framework dependencies described in [seekbar-robolectric](../seekbar-robolectric/README.md).
This runs the actual installer dispatch method against a simulated package
manager and captures Android Intents instead of opening a real installer.
No GitHub token, network, device or install is needed. An opened system
installer is not a confirmed installation.
