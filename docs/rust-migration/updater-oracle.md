# H06 — updater oracle inventory

Status: source/test inventory; no production changes and no updater/install run in this task. Evidence is the current `optimization` checkout.

## Wire format shared by generator and Android parser

`Tools/yumpatch.py` defines YUMPAT01 version 1. Its 96-byte big-endian header is magic (8), version (u32), base and target sizes (u64 each), base and target SHA-256 (32 bytes each), and operation count (u32). Limits are 512 MiB per APK, 4 MiB per operation, and 1,000,000 operations. Each operation emits bytes sequentially: COPY=0 + u64 base offset + u32 length; ADD=1 + u32 length + literal bytes. No paths, install commands, APK metadata, or executable payload format are encoded. References: `Tools/yumpatch.py` constants, `Header.encode`, `decode_header`, `reconstruct`; Android counterpart `TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiDeltaPatch.java` constants, `readHeader`, `applyOperations`.

Both sides bind reconstruction to exact base and target lengths/digests and reject unknown format/version, malformed operation counts, range overflow, under/overfill, trailing bytes, and truncation. Android stages to a uniquely named `.staging` file under caller-supplied app-private directory, streams with a bounded buffer, rechecks the base after reconstruction, rereads output for SHA-256, and deletes partial output on errors/cancellation. The patch stream remains caller-owned. This establishes byte identity only; it does not establish APK authenticity or authorize installation.

Python creation additionally inspects ZIP structure without decompressing members: bounded central directory, exact EOCD resolution, no ZIP64, duplicate/encrypted/overlapping members or inconsistent local headers, and required `AndroidManifest.xml`. It anchors unchanged compressed spans and emits deterministic bounded COPY/ADD operations. `verify_patch` and `reconstruct` are host-side utilities. Python is the producer/host oracle; Java is the on-device reconstruction implementation.

## Existing oracle/test coverage

- `Tools/test_yumpatch.py`: deterministic golden byte layout; deterministic ZIP shift and exact reconstruction; identical-file bounded operations; wrong base/target; malformed headers, op bounds and truncation; digest/total/EOF; malformed ZIP rejection; output preservation and partial-output cleanup. Its APK fixtures are synthetic unsigned ZIPs, never installed.
- `Tools/updater-tests/DeltaPatchTest.java`: cross-checks Java parser/reconstructor for exact bytes/metadata, all-ADD, multibuffer streaming, malformed headers and operation bounds, wrong base, target mismatch, every truncation of short fixture, max operation, cancellation/interruption, IO failure, concurrent attempts, mutation during reconstruction and staging cleanup. Patch builder/helpers are test-only synthetic data.
- `Tools/updater-tests/ApkChecksTest.java`, `PatchInstallPolicyTest.java`, `check_patch_import_route.py`, `README.md`: package/signature/version checks, ordinary install handoff policy/route and fake/simulated installer coverage. README explicitly says an opened system installer is not a confirmed install. These checks are separate from YUMPAT reconstruction.
- `Tools/updater-tests/run.sh`, `run-delta.sh`, `run-android-handoff.sh` are available entry points. This inventory does not claim they were executed.

## Suggested synthetic fixture matrix for an independent H06 gate

1. Small known base/target using COPY + ADD, with golden 96-byte header and exact patch bytes shared across Python and Java.
2. Empty/short/truncated header; wrong magic/version; zero, signed-overflow and over-limit sizes/counts.
3. COPY/ADD zero, negative-as-unsigned, over-limit, out-of-base and exact-end ranges; unknown opcode; output underfill/overfill; extra trailing byte and truncated literal.
4. Correct-size wrong base, wrong target digest, altered literal, and base mutation during reconstruction.
5. Short-read stream, injected IO error, cancellation before header/during hashing/after staging starts, thread interruption, and cleanup assertions.
6. Concurrent reconstruction into the same private directory, unique stage names, unrelated sentinel preserved, and invalid directory rejected.
7. ZIP producer inputs: valid deterministic APK-like archives with shifted/unchanged members; missing manifest, malformed EOCD, ZIP64, duplicate/encrypted/overlap/inconsistent entries, central-directory limit. Assert producer failure leaves no partial or replaced output.
8. Import policy boundary: reconstructed bytes still fail package/signature/version/ABI checks when invalid; valid result only dispatches the standard Android installer with user confirmation. Do not use a real account or auto-install in fixtures.

## Limits and next evidence

The fixtures prove format and host reconstruction behavior, not equivalence across every hostile input unless both suites are run against aligned fixtures. They also do not prove real signed APK acceptance, Play/Android installer behavior, device storage failure behavior, or update-over-existing installation. The test README says JDK 17 and locally available offline framework dependencies are needed for the Java suites. Keep signing keys and real APK/account data out of fixtures. If porting pure bounded delta math to Rust is proposed (H07), first extract these golden vectors and require differential Python/Java/Rust results; do not move ZIP parsing, Android package-manager policy, signature trust, or installation into the Rust kernel.
