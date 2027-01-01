# H06 — updater gap audit

Status: **source/test inventory only**. This audit inspects the current checkout and existing updater test sources. It does not run tests, build an APK, invoke an updater, or claim runtime parity.

## Existing seams and evidence

| Area | Present source and test seam | Evidence currently absent |
| --- | --- | --- |
| YUMPAT01 producer and host oracle | `Tools/yumpatch.py` produces and verifies the bounded COPY/ADD format. `Tools/test_yumpatch.py` has golden layout, deterministic ZIP-shift reconstruction, identical-input, corrupt-input and output-preservation cases. | No receipt from running the Python suite in this audit. The host fixture files are synthetic ZIPs, not Android-signed APKs. |
| Java reconstruction | `YumiDeltaPatch.apply` stages byte-verified output. `Tools/updater-tests/DeltaPatchTest.java` covers short reads, multibuffer input, malformed headers/operations, digests, cancellation, injected I/O, source mutation, unique concurrent staging and cleanup. | No receipt from compiling/running the Java suite here. Existing fixture generation is Java-local and Python-local; there is no checked-in shared golden patch consumed by both suites. |
| Producer/parser interoperability | `run-delta.sh` contains both directions: Java emits a small patch which Python verifies; Python emits a synthetic APK-like patch which Java applies and compares byte-for-byte. | The script was not run here. The interop fixtures are generated during a run, so there is no immutable shared fixture/hash to diff or archive independently. |
| APK admission | `YumiPatchImporter.prepare` reads installed package metadata, reconstructs in private cache, checks archive package/signer/version/min SDK/single-APK/native ABI, and rechecks the installed base before returning `Ready`. `PatchInstallPolicyTest.java` covers pure policy booleans. | No executable test calls `YumiPatchImporter.prepare` with a fake `Context`/`PackageManager`; the boolean policy test does not prove PackageManager extraction or the real base identity recheck path. No real signed fixture pair is available. |
| Android installer handoff | `YumiUpdateManager.installVerifiedLocalPatch` and the import activity provide the patch route. `check_patch_import_route.py` checks source text and manifest wiring. `run-android-handoff.sh` builds a Robolectric test for the Actions updater installer method. | The Robolectric handoff template targets the Actions APK path, not the local patch import path. There is no executable patch-specific check of content URI grants, installer dispatch failure, or resumed UI state. A handoff is not installation completion. |
| User-facing local patch flow | `YumiPatchImportActivity` owns picker/share/view intake, confirmation, verification, ready state, cancellation and install action. Static assertions cover its expected route. | No activity-level test receipt for rotation/process recreation, picker cancel/error, double taps, cancellation during reconstruction, or return from the system installer. No physical-device receipt. |
| Real update/install | Existing paths eventually hand a verified APK to Android's package installer. | No real signed candidate/baseline APK pair, supported ABI/device matrix, install-over-existing result, rollback receipt, or post-install version/signer verification from a device. No claim can be made about OS installer behavior from synthetic ZIP fixtures. |

## Exact fixture additions for a stronger H06 gate

1. **Shared wire fixture:** check in one tiny `base.bin`, `target.bin`, and `golden.yumpatch` trio (or a source-controlled text/binary fixture with hashes). Both Python and Java tests should read the exact same bytes and assert header fields, operation bytes, reconstructed bytes, and SHA-256. Preserve the existing generated two-direction test as additional coverage.
2. **Producer ZIP rejection matrix:** add one isolated synthetic target for each meaningful parser rejection: malformed EOCD/central-directory offset, oversized central directory, ZIP64 marker, duplicate names, encrypted entry, overlapping local spans, inconsistent local header, and missing manifest. Assert deterministic failure and that a pre-existing output remains byte-identical or a new output is absent. The current Python malformed-ZIP test visibly covers garbage, truncation, and missing manifest only.
3. **Patch importer package matrix:** use synthetic package-manager responses and APK-like ZIP archives to exercise: wrong target package, signer mismatch, target version below/equal/above policy, min SDK too high, split APK, missing or wrong-ABI native library, missing installed base, and source path/version changing after reconstruction. Assert rejection removes both staging and published `.apk` files and leaves the installed base untouched.
4. **Patch activity/handoff matrix:** in a framework-backed test, use a synthetic patch and fake installer resolver to assert user confirmation gates import, verification produces a ready artifact only once, URI is private-provider-backed with read grant, dispatch failure is shown accurately, cancellation clears owned temporary files, and returning from the installer does not claim success or auto-retry.
5. **Artifact/device receipt:** for install-over-existing, record a signed candidate and baseline APK SHA-256, package/version/signer, flavor/ABI, device API/build, selected fixture hash, exact commands, installer result, and post-install package identity. Do not count “installer opened” as “update installed.”

## Source-compatible local checks

These checks already have local entry points; they can catch source or pure-logic regressions without a device. They were **not run for this audit**:

```sh
python3 -m unittest Tools/test_yumpatch.py
bash Tools/updater-tests/run-delta.sh
bash Tools/updater-tests/run.sh
python3 Tools/updater-tests/check_patch_import_route.py
```

`run.sh` delegates to `run-delta.sh`, so invoking both is redundant; the first two commands plus the static route check cover Python producer, Java parser/policy, and source/manifest wiring. The optional `run-android-handoff.sh` needs the offline Robolectric dependencies and Android API jar documented in its script, and currently exercises the Actions installer path, not the patch-specific importer. These commands are test entry points, not evidence that this audit ran them.

## Gate boundary

The current local source/test structure gives useful coverage for the wire format, Java reconstruction, and static route policy. It does not yet provide an executable shared fixture, package-manager/importer integration test, patch-specific Android handoff test, or physical install receipt. Until those artifacts exist and the relevant suites are run against exact source and APK identities, H06 remains an oracle inventory rather than updater parity or installation acceptance evidence.
