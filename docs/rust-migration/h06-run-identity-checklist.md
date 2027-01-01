# H06 oracle run identity checklist

**Status: checklist only; no H06 command was run for this note.** Fill one record per command. A pass receipt is useful only when the source, shared fixture and toolchain identity below are frozen together.

## Freeze before a run

- Branch and source: branch name, full `git rev-parse HEAD`, `git rev-parse HEAD^{tree}`, and remote-tracking commit. Current inspected point is `optimization` at `c350160e9194215f36eabc895b7c34a916b4791c`; fetched `origin/optimization` is the same commit. Record this again at execution time.
- Dirty source: record `git status --porcelain=v1` and SHA-256 for every modified/untracked source or test file actually consumed. Current checkout is dirty and contains unrelated migration work; do not describe the commit alone as the full test input.
- H06 inputs: SHA-256 and byte length for `Tools/yumpatch.py`, `Tools/test_yumpatch.py`, updater Java production sources (`YumiDeltaPatch`, `YumiPatchInstallPolicy`, `YumiPatchImporter`, `YumiUpdateManager`, `YumiPatchImportActivity` as applicable), exact test/template/script files, Android manifest and provider paths when checking the route.
- Shared golden trio, once it is checked in: exact repository-relative path, format/version, each file's byte length and SHA-256 from `h06-shared-fixture-requirements.md`. Report whether both Python and Java read the exact same files; generated temporary fixture output is not a substitute.
- Host/environment: OS and architecture; `python3 --version`; Java and compiler full versions (`java -version`, `javac -version`); executable paths or toolchain image digest; `JAVA`/`JAVAC` overrides; locale and timezone if output depends on them. Do not include unrelated environment variables or secrets.
- Robolectric command only: hashes/versions of offline Maven jars/AARs and framework jars, `YUMI_ANDROID_JAR` API/version/hash, plus the values of the three configured directories (paths only). Keep the installed artifact/device identity separate from a simulated handoff receipt.

## Exact command and expected status

| Command | Expected status when prerequisites are present | What PASS means |
| --- | --- | --- |
| `python3 -m unittest Tools/test_yumpatch.py` | `PASS` | Host producer/format/reconstruction tests pass for their in-source fixtures. It does not prove Java interoperability or signed APK admission. |
| `bash Tools/updater-tests/run-delta.sh` | `PASS` | Java parser and pure policy run, static import-route check runs, then both temporary synthetic Python↔Java interoperability directions compare bytes. It does not read an immutable shared golden trio unless the script is updated to do so. |
| `python3 Tools/updater-tests/check_patch_import_route.py` | `PASS` | Static manifest/source route assertions pass only; no activity or PackageManager is executed. |
| `bash Tools/updater-tests/run.sh` | `PASS` | Actions updater file/UI fixture checks pass and the script delegates to `run-delta.sh`. Do not count it plus `run-delta.sh` as independent parser coverage. |
| `bash Tools/updater-tests/run-android-handoff.sh` | `PASS` or `BLOCKED` | With verified offline dependencies it checks the Actions installer Intent path under Robolectric, not local patch import and not a completed installation. If required env vars/dependencies are absent, record BLOCKED, not PASS. |

For every row record: `PASS`, `FAIL`, `BLOCKED` or `NOT RUN`; exit code; UTC start/end; stdout/stderr log path and log SHA-256; exact command with no credentials; source/fixture identity; and failure summary. A command not attempted is `NOT RUN`, never a pass. `java: command not found` with exit `127` is `BLOCKED` by environment.

## Receipts that stay separate

- Host parser/interoperability PASS does not prove `YumiPatchImporter.prepare` against PackageManager metadata, APK signer extraction, real content-URI lifecycle, Android install permission, or a device update.
- Robolectric installer dispatch PASS means an Intent was constructed/intercepted. It does not mean Android installed the package.
- A physical install-over claim additionally needs baseline/candidate APK SHA-256, package/version/signer, supported flavor/ABI, device API/build, exact URI/action/installer result, and post-install package identity. Keep user confirmation and installer ownership in Android.
- If the frozen source tree differs from `optimization`'s commit, bind the result to both the commit and dirty-file hashes. Do not claim a green run against current HEAD if the suite used another checkout.
