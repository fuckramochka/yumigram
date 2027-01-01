# H06 updater oracle source crosswalk

**Disposition: source coverage mapped; execution and importer parity unverified.** This crosswalk compares the H06 backlog checks with `updater-oracle.md`, the current updater sources, and test entry points. It records source coverage only; no suite was run here.

| H06 concern | Current source/test evidence | Remaining gap |
| --- | --- | --- |
| Correct base and target bytes | `DeltaPatchTest` reconstructs exact output, checks digests/lengths, wrong same-length base, target mismatch, and mutation during reconstruction. `run-delta.sh` generates fixtures in a temporary directory and tests Python-to-Java and Java-to-Python format interoperability. | There is no checked-in golden base/target/patch trio consumed by both implementations; the interop vectors are recreated per run. |
| Truncated/malformed patch | Java test rejects every truncation of a small valid patch and covers malformed header/opcode/count/range/underfill/overfill/trailing bytes. Python test coverage is inventoried separately in `updater-oracle.md`. | These are source cases, not run receipts. The backlog's “wrong base/truncated” cases are present at the parser layer. |
| URI intake | `check_patch_import_route.py` statically checks VIEW/SEND content URI filters, MIME types, private FileProvider, permission and the activity route. | No executable patch-activity test for content URI grants, picker cancellation/error, process recreation, double taps, or returned installer state. |
| Signer/package/version policy | `PatchInstallPolicyTest` checks package/version/min-SDK/signer/single-APK/ABI booleans. `YumiPatchImporter` performs PackageManager metadata extraction and signer comparison in production source. | The pure policy test does not call `YumiPatchImporter.prepare`; no fake-PackageManager test drives archive metadata, signer extraction, installed-base recheck, or importer staging cleanup. No real signed fixture pair. |
| Installer handoff | The Robolectric template exercises `YumiUpdateManager`'s Actions APK installer path with a shadow PackageManager and intercepted Intent. | It does not exercise the local patch route. No local-patch dispatch failure, URI lifecycle, resumed UI, or physical installer/install-over receipt. “Installer opened” remains distinct from “install succeeded.” |
| Producer ZIP rejection | Python oracle/test inventory describes deterministic producer behavior and malformed ZIP rejection cases. | The current inventory says malformed ZIP fixtures visibly cover garbage, truncation and missing manifest; fuller ZIP64, duplicate/encrypted/overlap/local-header/central-directory-limit cases need explicit shared cases and receipts. |

## Entry points and execution boundary

- `bash Tools/updater-tests/run.sh` compiles Java 17 host checks and delegates to `run-delta.sh`.
- `bash Tools/updater-tests/run-delta.sh` covers parser/policy, static route check, and temporary synthetic Python/Java interop.
- `python3 Tools/updater-tests/check_patch_import_route.py` is static source/manifest verification only.
- `bash Tools/updater-tests/run-android-handoff.sh` needs the documented offline Robolectric/API dependencies and exercises the Actions updater handoff, not local patch import.

The test sources and entry points exist, but this crosswalk is not an execution receipt. H06 still needs an immutable shared golden fixture, importer-level fake PackageManager cases (including wrong signer/base identity), patch-specific activity/handoff tests, and candidate-bound signed APK/device receipts before it can claim packaged updater acceptance. Keep ZIP/package/signature/install policy in the Android owner; H07's possible pure delta slice must remain byte-differential against Python and Java.
