# B05 unsupported-environment matrix

**Status: design-only.** This cross-check maps the current app ABI configuration to the proposed no-op handshake. No ABI, status values, or selector behavior are approved or implemented.

## Current package scope

| Environment | What source/config shows | B05 consequence | Proof still required |
|---|---|---|---|
| `arm64-v8a` app package | `TMessagesProj/build.gradle` and `TMessagesProj_App/build.gradle` filter app packaging to `arm64-v8a`; workflow artifact is named `Yumigram-arm64-v8a`. | This is the only currently evidenced app-packaged ABI. A future handshake can be evaluated here after its concrete archive and adapter are built. | Build the exact release-like variant; bind APK SHA, inspect DEX/JNI descriptor and native libraries, and record a successful link/no-op/legacy-path receipt. |
| `armeabi-v7a`, `x86_64`, `x86` | Rust bundle scripts and archive layouts include these ABIs, but app Gradle filters do not. Archive availability is not package support. | Treat them as unsupported by the current app package unless a future approved app configuration says otherwise. Their native archives alone must not make the selector report support. | Either keep package filters absent and prove the facade selects legacy before feature work, or separately change package scope and prove each ABI end to end. |
| ABI present in another product/variant | No exact variant output or APK inventory is available in this checkout. | Do not infer support from another module, `twidget`, or a Rust archive. | Record variant, merged manifest, resolved application ID, APK ABI inventory, native library identity and exact APK SHA. |

## Handshake and load failures

| Condition | Required safe behavior to freeze | Required receipt |
|---|---|---|
| ABI not packaged or no matching native library | Facade keeps the legacy implementation selected before any candidate operation. | Exact variant/APK ABI inventory plus an app-level unsupported-ABI path result. |
| Library or JNI entry cannot load/resolve | Select legacy before feature work; missing symbol is a facade/load failure, not a Rust status code. | Load error classification, selected backend, and proof that no candidate side effect ran. |
| Caller/callee ABI major or required minor is incompatible | Return a deterministic unsupported result if the call is safe; facade keeps legacy selected. | Frozen version compatibility table, call receipt and zero-capability result (or pre-call rejection). |
| Null or undersized request/output structure | Reject without out-of-bounds reads/writes; initialize outputs according to a frozen rule; do not enter feature work. | Frozen size/prefix rules and invalid-argument receipts for each boundary. |
| Unknown/reserved capability bit or unavailable capability | Advertise zero for unsupported output capabilities; do not dispatch the feature. Whether to reject or ignore unknown requested bits remains undecided. | Frozen bit map/status table and request/result/legacy-selection receipt. |
| Candidate returns a recoverable ordinary error | Legacy fallback is allowed only for a specifically approved, pure/idempotent slice with the same replayable input and live owner token. | Same-input differential, side-effect proof and fallback reason/status receipt. |
| Native process abort/fatal failure | No in-process fallback promise: release Rust `panic=abort` does not return control to the facade. | Separate crash/rollback handling, if required by the chosen slice; never label this a no-op handshake case. |

## Separate symbol gates

For the proposed JNI-wrapper path, the Rust C entry must survive the `build_rust_bundle.sh` objcopy allowlist and archive linking, CMake must reference it, and the final JNI wrapper must be retained by the existing `Java_*` export rule. For direct dynamic C access, the symbol also needs an explicit `exports.map` entry. These are distinct from selecting a packaged ABI and from proving legacy fallback.

The checkout has no B05 header, Rust function, JNI wrapper/call site, selector, or final-artifact evidence. Existing staticlib wiring is not proof of a B05 symbol or no-op behavior. Status values, version rules, structure layout, capability bits and outputs on errors remain open in `b05-status-code-freeze-gaps.md`.
