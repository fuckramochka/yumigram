# H06 shared golden fixture requirements

**Status: design only.** No fixture files were generated or modified, and no test was run. The current Python and Java suites both have an inline version of the same small vector, while the end-to-end script generates temporary vectors in each direction. H06 should make one source-controlled fixture trio the common parser/reconstructor oracle.

## Minimal immutable vector

Reuse the already-present `test_format_golden` values in `Tools/test_yumpatch.py` and `DeltaPatchTest`'s `--fixture` helper:

| File | Exact bytes (hex/ASCII) | Size | SHA-256 |
| --- | --- | ---: | --- |
| `base.bin` | ASCII `abcdef` (`616263646566`) | 6 | `bef57ec7f53a6d40beb640a780a639c83bc29ac8a9816f1fc6c5c6dcd93c4721` |
| `target.bin` | ASCII `abcXYZdef` (`61626358595a646566`) | 9 | `632d46b6c70546bdc06f58a586b2b6158db10fb5a2682de563d2c5a66d55b8ef` |
| `golden.yumpatch` | 130 bytes; expected SHA-256 `cd1e2ea5aee85a22ad011cfa9e99f8a0c685ce1dd4541f3128a035b0d3782c32` | 130 | `cd1e2ea5aee85a22ad011cfa9e99f8a0c685ce1dd4541f3128a035b0d3782c32` |

Expected patch layout, all big-endian:

- Header: `YUMPAT01`, version `1`, base size `6`, target size `9`, the two SHA-256 values above, operation count `3`.
- Operations: `COPY(0, 3)`, `ADD(58595a)` (`XYZ`), `COPY(3, 3)`.
- Full patch hex: `59554d50415430310000000100000000000000060000000000000009bef57ec7f53a6d40beb640a780a639c83bc29ac8a9816f1fc6c5c6dcd93c4721632d46b6c70546bdc06f58a586b2b6158db10fb5a2682de563d2c5a66d55b8ef0000000300000000000000000000000003010000000358595a00000000000000000300000003`.

This is a raw byte-format vector, not an APK and not evidence of package authenticity. Do not label it as signed or installable.

## Consumption requirements

1. Keep exactly one checked-in trio and a small manifest containing sizes, SHA-256, format/version and operation summary. Python and Java tests should read these same bytes; remove duplicated inline expected patch construction only after both consumers refer to the shared path.
2. Verify the fixture's own digests before parsing so accidental edits fail as fixture-integrity errors. Then assert parsed fields, operation sequence (where exposed), exact reconstructed target bytes, and target digest.
3. Keep malformed vectors derived in each test from this canonical input, or check in separately named negative fixtures only when those exact bytes need cross-language equality. Do not silently regenerate/overwrite the golden trio from either implementation.
4. Preserve the existing random/large/chunking, cancellation, IO-failure, mutation and ZIP-shift tests as additional coverage. The 6-byte fixture cannot prove those streaming or ZIP producer behaviors.
5. A future producer-specific ZIP fixture is a separate concern: fix ZIP member order, timestamps, metadata, compression method and tool/version expectations, or compare reconstructed bytes and declared digests instead of assuming compressed output is stable across runtimes. Never use this synthetic vector to claim signed-APK admission.

## Current source anchors

- Python format golden: `Tools/test_yumpatch.py::TestYumPatch.test_format_golden`.
- Java cross-language fixture seed: `Tools/updater-tests/DeltaPatchTest.java --fixture`.
- Both-direction temporary interoperability: `Tools/updater-tests/run-delta.sh`.

All are source evidence only. Shared-file consumption, test execution, Android `YumiPatchImporter.prepare` coverage, PackageManager signer extraction, and signed install-over receipts remain unverified.
