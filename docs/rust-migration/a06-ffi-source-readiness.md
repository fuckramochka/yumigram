# A06 FFI source readiness

**Disposition: ADR is a proposal; no new shared ABI is implemented or approved.** This is a source/configuration audit. No native build was run.

## Confirmed in the tree

- `jni/rust-bundle/Cargo.toml` builds one `staticlib` named `tgrust`; release sets `panic = "abort"`. `build_rust_bundle.sh` compiles it per Android target and links the archive into the Android native libraries. This supports the ADR's process-fatal panic caveat: do not promise in-process fallback after abort, OOM, or native memory faults.
- Existing boundaries remain distinct: Wallet Engine has generated UniFFI bindings; MTProto has its own C ABI and `mt_engine_abi_version()` check; other bundled crates expose their own APIs. These do not establish the ADR's proposed common versioned batch/status contract.
- CMake imports `prebuild/lib/${ANDROID_ABI}/libtgrust.a`. The current Gradle `abiFilters` selects only `arm64-v8a`, although Rust toolchain/build scripts and checked-in archives cover arm64, armv7, x86 and x86_64.
- The bundle script uses an explicit `llvm-objcopy --keep-global-symbol` allowlist. A future kernel symbol needs to be deliberately retained there and linked with its matching C header/adapter; merely adding an exported Rust function to a crate is insufficient.

## Claims that remain design guidance

The fixed-width/versioned structs, `struct_size`, stable status set, no-partial-output rule, generic capability handshake, max-batch policy, caller-buffer ownership, and Java fallback described in `adr/ffi.md` are normative proposals only. The generic handshake is not present. MTProto's ABI version function is an engine-specific precedent; do not treat it as proof of a common handshake. Ordinary-error fallback is also slice-specific: the repository does not yet prove that retrying any operation through Java is safe, especially for stateful effects. Limit that claim to pure, idempotent slices with a checked input/output contract.

`panic=abort` is confirmed for the Rust bundle's release profile, not a blanket statement about every Rust crate or every build profile. Also, a Rust status code can only trigger fallback if the concrete adapter returns normally and the candidate has not already performed effects.

## Platform and build blockers

- No A06-specific C ABI header, symbol, JNI facade, handshake, or status mapping exists. The bundle currently aggregates existing Rust libraries; it does not expose a general-purpose new-kernel bridge.
- The matching Rust archive is an imported prebuilt per ABI. Adding a call requires a bundle crate/dependency or explicit linkage path, symbol retention, ABI-specific archive regeneration, and a native adapter compiled into the intended `.so`.
- The documented build path requires the pinned Rust toolchain plus Android targets, Android NDK toolchain utilities, initialized path dependencies/submodules, and the repo's CMake/Gradle native build. Current shell inspection found `ANDROID_NDK_HOME` unset and no `cmake` or `java` executable on PATH, so this workspace cannot establish a complete Android bridge build here. `cargo`/`rustc`/`rustup` are present; that alone does not verify Android target buildability.
- Android packaging currently filters to arm64. If other ABIs are in scope, their Gradle filters, generated archives, adapter objects, and package coverage need to agree; if arm64-only is intended, say so in the slice acceptance record.
- Existing source cannot prove runtime fallback, thread/lifetime safety, ABI compatibility, or bridge-inclusive performance. Those need a concrete slice, executable differential/negative tests, matching Android artifact, and device receipts.

## Minimum next evidence

Before approving the first A06 slice, name its symbols and fixed-width layout, status semantics, batch bounds, ownership/lifetime and side-effect model; wire the exact symbol through the archive-retention allowlist and platform adapter; then record successful per-target build/link and symbol inspection. Keep legacy selected by default until differential, hostile-input, and device gates pass. No generic migration of Wallet, MTProto, or twidget APIs is implied.
