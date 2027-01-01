# H02 — DEX descriptor receipt plan

**Disposition: NOT RUN / NOT DEX VERIFIED.** No candidate APK bytes or Android DEX inspection tool is available in this checkout. This is a plan for a candidate-bound receipt, not a descriptor result.

## Bind the APK first

Do not inspect a filename or a SHA copied from a report. Obtain the APK with its workflow provenance, retain the bytes, then record:

- role (`candidate`), workflow run/job/artifact ID, immutable location, retrieval time and custodian;
- filename, byte size, and locally recomputed SHA-256;
- source commit and tree, dirty-state and recursive submodule record, build target/variant, and toolchain pins;
- package ID, version, ABI and signer-certificate SHA-256 from the same APK;
- inspection tool/version, exact command, exit code and sanitized output reference.

The candidate SHA-256 must match the identity used by J08/J09 and every H02 runtime receipt. A changed APK requires a new receipt.

## Extract the descriptor evidence

For the retained APK, inventory every `classes*.dex` entry, not just `classes.dex`. Use an available Android SDK `apkanalyzer`/`dexdump` installation or a pinned DEX disassembler; record its exact version. Extract each DEX to a private temporary inspection directory, dump class and method descriptors, and keep the raw dump alongside a sanitized searchable index. Example command sequence, to be adapted to the pinned tool versions and **not run here**:

```sh
unzip -Z1 "$APK" | rg '^classes([0-9]+)?\.dex$'
apkanalyzer dex packages --defined-only "$APK"
# For every classes*.dex extracted from this same APK:
dexdump -d classesN.dex
```

`apkanalyzer` package output is an inventory aid; it is not the complete overload descriptor proof. The detailed dump must retain the declaring class, method name, parameter descriptors, return descriptor, access flags, and any bridge/synthetic methods for each relevant overload.

## Compare these source declarations

Use `h02-signature-source-crosswalk.md` as the source-side list. At minimum, index:

- `PluginsController$PluginsEngine` declarations and the packaged class implementing the interface;
- the two `openPluginSettings` overloads and two `openPluginSetting` overloads independently;
- hook methods whose Kotlin parameters are nullable, generic, nested, callback-based, or overloaded, especially pre/post request and single/plural update hooks;
- generated SDK/interface references and their actual DEX method signatures.

For every source declaration, the receipt should pair the Kotlin source location with the exact DEX class+descriptor, mark return/parameter/nullability/generic/bridge findings separately, and record `MATCH`, `MISMATCH`, or `NOT PRESENT`. Do not infer nullable or generic semantics from a raw JVM descriptor alone; document the source-to-descriptor rule used.

The Python `@joverride` declarations are not DEX methods. Bind their source file and packaged SDK asset/version/hash separately, then keep Chaquopy overload dispatch and callback behavior as runtime checks. `ClassProxy`-generated classes are created dynamically; a static APK DEX dump cannot prove their generated descriptors or verifier behavior. They need a separate instrumented receipt on the same APK.

## Receipt skeleton

```yaml
gate: H02
status: NOT RUN
artifact:
  role: candidate
  workflow_run_job_artifact: NOT_RECORDED
  apk_path: NOT_AVAILABLE
  size_bytes: NOT_AVAILABLE
  sha256_recomputed: NOT_AVAILABLE
  package_version_abi_signer: NOT_VERIFIED
build_inputs:
  source_tree_dirty_submodules: NOT_RECORDED
  variant_toolchain: NOT_RECORDED
dex_inventory:
  classes_dex_entries: NOT_AVAILABLE
  tool_name_version: NOT_AVAILABLE
  command_exit_code: NOT_RUN
  raw_dump_reference_sha256: NOT_AVAILABLE
comparison:
  source_crosswalk_revision_sha256: NOT_RECORDED
  declarations_compared: NOT_RUN
  overload_descriptor_results: NOT_RUN
  synthetic_bridge_results: NOT_RUN
  python_sdk_asset_hash: NOT_RECORDED
runtime:
  chaquopy_overload_dispatch: NOT_RUN
  classproxy_generated_descriptor_verification: NOT_RUN
  device_fingerprint_api_abi: NOT_RUN
reviewer: NOT_ASSIGNED
```

## Current blockers

The local inventory found no Java, `apkanalyzer`, `dexdump`, `jadx`, `baksmali` or `apksigner`, no attached ADB device, and no exact candidate APK. Consequently no DEX was extracted or dumped, no descriptor was compared, and no plugin dispatch was exercised. The existing H02/H04 source checks remain source-only and do not satisfy this receipt.
