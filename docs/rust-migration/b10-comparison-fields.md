# B10 — old/new comparison fields

**Status: NOT RUN.** This field list is pinned to repository declarations inspected in `Dockerfile`, the Gradle wrapper and modules, and Rust toolchain files. It is not a claim that these versions resolve, install, build, or reproduce an APK.

## Inputs that must be identical across paired rows

| Field | Current declared value | Record per run |
|---|---|---|
| Source | `optimization` at the recorded commit | Full commit SHA, tree SHA, dirty-state receipt |
| Submodules | Recursive checkout required by Docker build | All path/SHA pairs and init status |
| Build command | `:TMessagesProj_AppStandalone:assembleAfatStandalone`; plugin target separately `assembleAfatDebug -PpluginTest` | Exact command, flavor/variant, exit code |
| Wrapper | Gradle `9.9.2` | Distribution checksum and resolved Gradle version |
| AGP | `9.5.2` | Resolved plugin artifact/version |
| JDK | Docker base `gradle:9.9.2-jdk17-noble`; Java target compatibility 17 | Base image digest, vendor/build/version |
| Android SDK | API 36; build-tools `36.0.0`; command-line tools archive `15859902` | Package revisions and installed package inventory |
| NDK/CMake | App NDK `27.2.12479018`; Media3 NDK `28.2.13676358`; CMake `3.22.1` | Resolved NDK/CMake versions, compiler revisions, target ABI |
| Rust | Bundle/client `1.99.1`; gram-wallet `1.96.1` plus rustfmt/clippy | Toolchain per crate, host/target, components, lockfile hashes |
| Python | Docker requests Python `3.11` | Python and package versions used by plugin SDK/Chaquopy |
| Caches/signing | Build cache and ccache used by current Docker command; signing policy must match | Cache state, keystore identity/cert digest (never secret bytes) |

The comparison must also record dependencies and generated inputs separately: Gradle dependency lock/verification state, all eight observed Cargo.lock roots, submodule SHAs, generated code/assets, and warnings. If an upgrade changes a dependency or generated output, tag that as a confounder rather than attributing it to the compiler alone.

## Per-row outputs

1. Environment manifest: image digest, OS, every resolved tool above, SDK package inventory, environment variables that affect builds, and clean checkout proof.
2. Build receipt: exact command, start/end, exit code, sanitized stdout/stderr, warnings, cache policy and dependency deltas.
3. APK receipt: path/content-addressed URI, byte count, SHA-256, package/application ID, version code/name, SDK levels, signer certificate digest, and complete ABI set.
4. Native receipt: each `.so` path, machine/class, build ID, SONAME/NEEDED, linker and Rust metadata where available, load alignment/page-size result, plus matching symbol archive/build IDs.
5. Separate performance receipt, only if measured with paired same-device C01/C10 protocol: exact device/build/APK, thermal state, corpus hash, repetitions, p50/p95, frame/jank and memory metrics. Host compile duration is recorded as build output, not runtime performance.

## Matrix labels

- `OLD-PINNED`: B01-declared values resolved from a controlled image, not merely inferred from tags.
- `NEW-ONE-CHANGE`: one candidate component changed while all other rows/inputs remain frozen.
- `NEW-COMBINED`: complete proposed stack, measured as its own row after isolated changes.
- `REPRO-OLD` and `REPRO-NEW`: independent clean builds for B09 artifact comparison; exact signed bytes must match their corresponding reference when reproducibility is claimed.

## Blocking inputs

B04's CI #315 APK bytes and provenance are unavailable; B09 therefore has no verified reference/build pair. The current host also lacks Java, Gradle, CMake, Docker, SDK/NDK, and an attached device. Leave all rows **NOT RUN** until B01 supplies controlled resolved toolchains and B04/B09 establish a verified artifact. Do not infer a toolchain upgrade result from the declared pins alone.
