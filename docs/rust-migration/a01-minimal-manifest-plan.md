# A01 — minimal baseline manifest plan

**Status: PLAN ONLY / MANIFEST NOT CREATED / BASELINE NOT CLOSED.** This plan lists the minimum fields needed to make the declared T32 source and release baseline reproducible and reviewable. It does not claim those values have been gathered, and it does not authorize a build or release.

## Current state to reconstruct

The integrity audit at [`a01-baseline-integrity-audit.md`](a01-baseline-integrity-audit.md) found that the superproject HEAD and tree match the recorded T32 identifiers, but no `baseline-manifest.json` exists. The 30 recursive gitlinks are uninitialized. The working tree contains tracked and untracked changes outside the T32 commit. The reported APK bytes were unavailable for independent digest and signer verification.

Therefore keep two identities distinct in the future manifest:

1. **Declared T32 baseline** — the recorded commit/tree and its expected recursive gitlink SHAs, with APK evidence marked reported or unavailable unless the exact artifact is retrieved and inspected.
2. **Current workspace snapshot** — a separately captured source state that includes current tracked/untracked modifications and the actual submodule availability state. Never label it clean T32 or silently fold its changes into the T32 baseline.

## Required manifest fields

Use stable keys and literal values; use `NOT_RECORDED`, `NOT_AVAILABLE`, or `NOT_VERIFIED` instead of omitting a field or inferring it. For every field include `status`, `value`, `evidence`, and `captured_at`; evidence should point to an immutable artifact or sanitized command output where possible.

### 1. Manifest identity and capture

- `manifest_schema_version`
- `manifest_id` (content-derived or otherwise immutable identifier)
- `capture_timestamp_utc`
- `capture_host_os_arch` (no usernames, home paths, or secrets)
- `capture_commands` and tool versions
- `scope` (`declared_t32_baseline` or `current_workspace_snapshot`)

### 2. Git source identity

- `repository_remote_identity` (canonical repository URL; no embedded credentials)
- `branch_or_ref`, `commit_sha`, and `tree_sha`
- `working_tree_state`: clean/dirty plus explicit tracked diff digest and untracked inventory digest
- For each untracked path: path, type, and content SHA-256; exclude secret contents and mark any intentionally omitted paths
- `submodules_recursive`: each path, expected gitlink SHA from superproject, observed checkout SHA or `NOT_INITIALIZED`, dirty/clean status if initialized, and evidence
- `gitmodules_sha256` and recursive submodule command output digest

For T32, seed values only from the checked evidence: commit `c350160e9194215f36eabc895b7c34a916b4791c`, tree `fe844f9a3d520a5a073f98ded5bfcce105487af9`. These identify the superproject only. Do not invent observed submodule checkout state; current audit reports all 30 as uninitialized.

### 3. Build inputs and configuration

- Build system and wrapper versions: Gradle, AGP, CMake, NDK, JDK, Rust toolchain, Cargo, Android SDK/build tools, compiler/linker versions
- Host OS/architecture and environment inputs that affect output (allowlist only; no credentials or secret environment values)
- Build workflow and immutable CI run/job identifier, source SHA, runner image, and artifact provenance
- Exact task/command, build type, flavor, signing mode (never key material), min/target SDK, ABI filters, build flags, and relevant feature switches
- SHA-256 for Gradle/Cargo lockfiles, version catalogs, build scripts/configuration, and generated inputs that affect packaging
- **Resolved Rust build selection** per target ABI: workspace/package IDs, enabled Cargo features (including defaults, implicit optional-dependency features, and `--features`/`--no-default-features`), selected profile and package overrides, and the exact sanitized encoded Rust flags. `Cargo.lock` pins dependency resolution but does not capture the selected feature/profile/flag invocation; preserve the build command and effective non-secret values separately. For this tree, crosswalk the values to `TMessagesProj/jni/rust-bundle/Cargo.toml` and `Cargo.lock`, `rust-toolchain.toml`, and `TMessagesProj/jni/prebuild/build_rust_bundle.sh` (including its per-target `cargo build --lib --locked --profile ... --target ...` invocation and `CARGO_ENCODED_RUSTFLAGS`). Do not infer historical APK inputs from the current checkout.
- **Resolved Android native tool mapping** per packaged ABI: Android ABI, Rust target triple, NDK Clang target triple and API suffix, selected `CC`/`CXX`/`AR`/Cargo linker executables (record sanitized paths or tool identities, not host usernames), and emitted archive path plus its digest. The bundle script has an explicit `rust_target_of()` map and target-specific NDK compiler/linker exports; source declarations alone do not establish which ABI archives were actually built or packaged. Keep these source mappings separate from the APK-derived ABI/ELF inventory.

If a value cannot be recovered from the exact build job or source snapshot, keep it unverified. A locally installed tool version is not proof of the version used to build the historical APK.

### 4. Artifact inventory

For each artifact, record role, filename, immutable storage reference, byte size, recomputed SHA-256, producer/job, capture time, and availability status. At minimum include the APK/AAB, mapping and native symbols if produced, build logs, dependency/license or SBOM outputs, and inspection reports.

For each APK specifically record:

- Package/application ID, version name and version code, variant/flavor, min/target SDK, and supported ABI inventory from the actual bytes
- Signing certificate SHA-256 fingerprint and verified signing schemes; never include a private key, keystore password, or secret
- Every packaged native library path, architecture, ELF build ID, dependency inventory, and load alignment/16 KB assessment
- APK file size and SHA-256 recomputed from retained bytes

The T32 APK size and digest currently available in `artifact-baseline.md` are reported lookup values only. Until exact APK bytes are available, set artifact availability to `NOT_AVAILABLE` and digest/signer/contents verification to `NOT_VERIFIED`; do not promote the report values to verified fields.

### 5. Release surface inventory

- Localization resource inventory and digest by packaged locale
- Feature registry and route-level parity inventory revision/digest, with each row's verified state and owner
- Native symbol inventory and public Java/Kotlin/plugin ABI descriptor inventory, each generated from the exact source/artifact and tied to the same identity
- Manifest permissions, exported components, intent filters, and SDK declarations from the exact APK
- Supported device/API/ABI matrix, clearly distinguishing source claims from artifact/device evidence

Mark source-derived inventories and APK-derived inventories separately. Do not imply runtime support merely because build scripts mention an ABI.

### 6. Evidence and status

- Evidence index with immutable path/URL, SHA-256, producer, tool version, and associated source/artifact identity
- Per-field disposition: `VERIFIED`, `REPORTED`, `NOT_VERIFIED`, `NOT_AVAILABLE`, or `NOT_APPLICABLE`
- Reviewer, review date, and unresolved mismatch/limitation list
- Explicit rule that every build, device receipt, and inspection result names the exact APK SHA-256 and source/submodule identity it applies to

## Closure criteria

A01 can be marked complete only when:

1. A manifest is created for the declared baseline and a separate record exists for any changed current workspace snapshot.
2. Required recursive gitlinks are checked out at the recorded SHAs in a controlled baseline worktree and their status is recorded. This plan does not perform that checkout.
3. Exact baseline APK bytes are retrieved from a trusted immutable source, then size, SHA-256, signer, package/version, ABI and packaged ELF details are independently recomputed/inspected. This plan does not retrieve the APK.
4. Build provenance/tool versions and remaining manifest fields are backed by the original build record or explicitly remain unresolved; no historical value is guessed from the present host.
5. Independent review confirms every required field is populated or has a justified unresolved status, and no `REPORTED`/`NOT_VERIFIED` field is represented as a pass.

Until these conditions are met, the baseline remains partial. This manifest plan itself is not a manifest and does not close A01.

## References

- [`a01-baseline-integrity-audit.md`](a01-baseline-integrity-audit.md) — observed source, worktree, submodule, and artifact gaps.
- [`artifact-baseline.md`](artifact-baseline.md) — reported T32 APK values and retrieval limitation.
- `YUMIGRAM_RUST_MASTERPLAN.md` §§1, 1.1, 3 — baseline identity and planned manifest coverage.
