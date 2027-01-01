# Cross-module JNI/QA source audit — R10 guard

**Scope:** Exact committed tree 8990bf2 (R5–R8 plus earlier optional ABI additions); JNI audit made no application code changes; the separately described narrow TextStyleRustBridge QA fix was applied. Not proof of full APK or ART/device behavior.

## JNI descriptor qualification

`Tools/rust-migration/r10-cross-wiring/check_jni_prototypes.py` reads native declarations from exact Java blobs and generates headers via actual javac `-h`, then forces each exact C translation unit to include its declaration header before syntax compilation. This closes a gap in the previous name-only wiring check: Java argument/return types and static method owner must agree with C JNI types, not simply export name.

- 14 Java native declarations from 13 classes; 12 JNI C translation units.
- 60 syntax compile checks: host plus NDK27c API24 aarch64, armv7a, i686, x86_64.
- Negative control modifies one DialogSort bridge parameter from `jboolean` to `jint` in a temporary source; compile rejects conflicting types.
- Explicit Gradle selector `yumiCoreExperiment == "true"`, BuildConfig flag, off-default CMake option, QA-to-CMake mapping, minSdk24, JNI keep rules and broad plugin keep policy checked. The existing owner methods use API24-or-earlier Java APIs in the inspected hot paths (e.g. BooleanSupplier, Float.isFinite, ArrayList.sort), but this is source review, not complete lint/Android runtime proof.
- No JNI descriptor mismatch found in this committed snapshot.
- Rerun against committed R9 `03dd0fe` includes 16 declarations /14 classes /13 C units, all 65 host + four ABI syntax checks pass.
- Integrated host `-Xcheck:jni` capability-rejection smoke fixture links all 13 real C translation units together against three aggregate models: absent ABI, compatible v1 without optional kernels, incompatible ABI with every advertised kernel implemented as an abort tripwire. All 16 genuine JNI entries return the expected null/false/-1 (95 assertions per mode), all input/output arrays and direct PCM buffers remain unchanged, none of the incompatible abort functions is invoked. This explicitly includes ID3, round inset, sticker, voice sort, and both caption PCM entries; it proves C rejection boundary behavior, not app-level Java fallback or ART.

## Cross-module fallback concern: style interval coverage

Actual R4 `TextStyleRustBridge.tryProject` validates the STY1 magic, length, order, flags subset and URL reference bounds. Its decoder currently accepts a syntactically valid empty wire for a nonempty source, truncated coverage, inserted gap coverage and out-of-source intervals. The correct current native kernel can legitimately emit an empty wire when the source would exceed MAX_RUNS, so a zero wire is ambiguous. This is **a synthetic faulty-backend validation gap**, not evidence that the verified native kernel currently emits invalid styling.

Applied narrow QA fix (diff reproduced by `style_coverage_proposal.patch`) independently compares source union coverage and returned segments in O(input+output), and makes a zero result for nonempty owner input retry the Java authoritative function. The valid run-cap overflow still ultimately produces the exact legacy empty result. Existing native ABI/magic and Rust code remain unchanged. Structurally valid wrong flags or owner selection within complete coverage still require existing differential parity verification; the proposal does not claim to fully detect arbitrary corrupt native output.

`check_style_fallback.py` compiles exact pinned old bridge and isolated proposed candidate against minimal fixture types; 6,009 assertions:
- Four malformed wire cases reproduced baseline acceptance and candidate null fallback.
- 3,000 deterministic randomized valid projections accepted, same outputs with leading interval deleted rejected.
- Empty-cap sentinel retries original owner by design.
- Scoped Java API36 compile passed; exact app source now contains this tested guard.

### Applied guard full owner rerun
Exact owner fixture (1,468 cases per mode): present QA=true and QA=false each 1,272,978 assertions; absent, mismatched ABI and missing-capability QA=true each 1,063,759 assertions. Scoped API36 compilation passed, original owner safe/legacy dispatcher SHA256 unchanged (`1c514fac88e309cd1190c969aa945f2ea6a03bdabe0cd849cc50aa904590f4a6`).

Host median µs after hardening: 128 entities legacy50.96→Rust37.04; 256 legacy170.87→36.35; 512 legacy533.14→89.94; 1000 legacy1676.79→481.28. 1000-case gain remains ~3.5× for this mixed corpus but is less than prior measurement because ambiguous cap output now retries the original Java path. Java allocation at1000 is 111,610→114,008 bytes/call, excludes native heap; no RAM benefit claimed. 100 entity path bypasses Rust. This rare-cap tradeoff preserves authoritative semantics.

## Reproduction

`python3 Tools/rust-migration/r10-cross-wiring/check_jni_prototypes.py` (set `YUMI_WIRING_TREE=<commit>` for another committed snapshot).
`python3 Tools/rust-migration/r10-cross-wiring/check_style_fallback.py`.

No APK, physical device, ART instrumentation or app-level speed claims. The JNI audit reads immutable git trees; the style hardening oracle checks the actual bridge against its exact tested proposal.
