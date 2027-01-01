# B10 — toolchain upgrade readiness

**Status: DEFERRED / NOT STARTED.** B10 depends on B09. No old/new toolchain build comparison is possible from this checkout: the exact CI #315 APK bytes are unavailable, Android build tools are absent, and no device is attached. This is a readiness record, not an upgrade recommendation.

## Inputs already recorded

- B01 lists repository declarations: Gradle 9.9.2, AGP 9.5.2, API/build-tools 36, CMake 3.22.1, app NDK 27.2.12479018, a Media3 NDK 28.2.13676358, Rust toolchains 1.99.1 / 1.96.1 by component, and Python 3.11 in the build image. Exact resolved versions/image digest still need capture.
- The inspected host lacks Java, Gradle, CMake, Docker, SDK manager, NDK and an attached ADB device. Host Rust 1.100.0 does not establish the pinned Rust toolchains or Android targets.
- B04 records CI #315 metadata and a reported APK digest, but the APK bytes were not retrieved. That digest cannot be verified locally.
- B09 requires a reference APK and an independently rebuilt APK with matching source/submodule/tool inputs, package/version/signer/ABI, native ELF evidence, and exact byte hash before it can pass.

## Required comparison matrix

Freeze the matrix only after B09 has an immutable, verified reference. Keep every row on the same source commit, recursive submodule SHAs, lockfiles, build flavor/variant, signing identity, cache policy, and build command. Change one toolchain component at a time, then run the full candidate upgrade as a separate row.

| Row | Toolchain | Required result |
|---|---|---|
| O0 | Exact old/pinned resolved image and components | Clean baseline build, artifact identity, dependency graph, warnings, native/package checks |
| N1..Nn | One proposed component change per row (JDK, Gradle/AGP, SDK/build-tools, NDK/CMake, Rust) | Build outcome and dependency/configuration changes isolated to that component |
| N-all | Complete proposed set | Clean build and same checks as O0; separate result, not inferred from N1..Nn |

For each row, record image digest and tool versions, commands and exit codes, build duration, dependency/lock changes, warnings, APK size/hash, package/version/certificate/ABI, native library set/build IDs/alignment, and applicable performance measurements. Compare performance only on the same device and workload with the C01/C10 paired protocol; B10 must not treat host build time as app performance.

## Gate order and unresolved evidence

1. B01: obtain controlled old and proposed toolchain environments with resolved versions and build inputs.
2. B04/B09: obtain the exact historical APK or designate a new immutable reference; verify provenance and complete artifact identity/reproducibility.
3. B08: establish the supported ABI/flavor and page-size validation matrix.
4. Run the old/new build matrix in clean environments, retain raw receipts, and compare dependency changes separately from performance.
5. Record an ADR with supported/rejected upgrade options, compatibility and performance results, rollback path, and explicit owner decision.

Until these inputs exist, every matrix row is **NOT RUN**. Do not promote an upgrade or claim a baseline comparison from the current host observations.
