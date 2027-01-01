# R3 emoji — optional production owner and native ABI qualification

Supersedes the isolated-only disposition for this candidate in
`r3-emoji-candidate.md`. The owner insertion and independent versioned
native module are prepared and tested. Shared aggregate module/CMake/
prebuild integration belongs to the root integrator. **No ordinary
application behavior switches to Rust.** No claim of complete APK, Android
rendering performance, battery or device acceptance.

## Exact new files and owner insertion

- `TMessagesProj/src/main/java/org/telegram/messenger/Emoji.java`: only
  eight added lines at the existing public `parseEmojis(CharSequence,int[])`
  entry point. The exact old method body remains intact (test compares bytes).
  `BuildConfig.YUMI_CORE_QA_EXPERIMENT` must be true and the input must be
  an immutable String. Otherwise execute the original parser directly.
- `.../messenger/EmojiRustBridge.java`: conservative plain-text fast path in
  Java; optional native only for 1024–16384 UTF-16 unit strings containing
  potential emoji with sampled candidate density <= 1/4. Short, dense,
  unbounded, mutable/custom CharSequence and unavailable/invalid outputs
  remain legacy. This threshold is a host-based experimental hypothesis,
  not a device-qualified release policy.
- `TMessagesProj/jni/yumi-core/src/emoji.rs`: single Rust scanner for the
  tested isolated and actual optional Android ABI; no duplicated parser.
  Input membership is a Java-owned invocation snapshot, not assumed Unicode
  tables or persistent state. Fallible code accumulation, bounded inputs and
  caller-owned output avoid unbounded native allocations. The test wrapper
  `parse` is for host differential tooling; production invokes
  `project_wire`, not the host allocation-expect path.
- `TMessagesProj/jni/rust-bundle/src/emoji_bridge.rs`: C ABI
  `yumi_core_emoji_parse_utf16_v1`. Input <=16,384 units, membership <=512,
  exact output capacity `4+5*len` i32, explicit optional-counter flag,
  pointer length/alignment checks. Caller owns non-aliasing buffers.
  Return -1 on error with output discarded. No retained text, heap handle,
  callback, cross-account data, or Rust allocator buffer crossing JNI.
- `TMessagesProj/jni/yumi-core/include/yumi_emoji_bridge.h` and
  `.../bridge/yumi_emoji_jni.c`: weak capability symbol and matching ABI
  version gate; bounded C allocation, JNI copies and releases, no critical
  Java pins, no native persistent account state. Older ABI v1 archive with
  no emoji symbol remains valid and falls back, as does mismatch or absence.
- `Tools/rust-migration/r3-emoji/src/lib.rs`: host harness reuses exact
  production Rust candidate source so behavior cannot drift.
- `Tools/rust-migration/r3-emoji/ProductionBridgeTest.java`,
  `check_production_bridge.py`, `check_android_emoji_link.sh`: exact
  source owner, native bridge, fallback and Android ELF link proof.

Java public mutable `EmojiData.dataCharsMap` remains the authority. The
selector snapshots current keys, checks the table is observably unchanged
after the native call and on failure returns null to legacy without changing
the caller counter. Concurrent HashMap mutation has no supported atomic
semantics in the original code; do not claim concurrent plugin mutations are
made thread-safe by this candidate. The native response uses EMJ1 magic,
counter flag/value, range count, and ordered start/end/code unit lists.
Decoder rejects impossible counter transitions (including unsigned wrap
delta), invalid headers, caps, out-of-range/overlapping spans, bad code units,
under/overfilled/trailing wire. The counter changes only after complete
validation. Some exact malformed source outputs have overlapping ranges;
the conservative decoder rejects them and preserves original Java behavior
through fallback. Normal JNI/C memory failure and missing/invalid response
fall back; pending VM OOM and fatal native failures are not deliberately
swallowed. Full application process OOM is not guaranteed recoverable.

## Shared integration instructions (root only, avoid conflicting edits)

1. `TMessagesProj/jni/yumi-core/src/lib.rs`: add `pub mod emoji;`.
2. `TMessagesProj/jni/rust-bundle/src/lib.rs`: add `mod emoji_bridge;`.
3. `TMessagesProj/jni/CMakeLists.txt`: add
   `yumi-core/bridge/yumi_emoji_jni.c` beside existing
   `yumi-core/bridge/yumi_core_jni.c` in tmessages sources.
4. `TMessagesProj/jni/prebuild/build_rust_bundle.sh`: add
   `emoji_parse_utf16_v1` to the expected new archive symbol list beside
   waveform symbols. Existing wildcard keep-global-symbol `yumi_core_*`
   already retains it. Do not bump ABI version: optional capability is
   independently checked and missing v1 archives intentionally remain
   compatible. If full aggregate cannot rebuild tonight, old archive
   absence is explicitly tested and must not be reported as native active.
5. Existing `TMessagesProj/proguard-rules.pro` messenger.* native keep rule
   covers `org.telegram.messenger.EmojiRustBridge` and its static native
   method; production `exports.map` exports Java_* and localizes other
   symbols, verified in isolated NDK links. No new rule needed unless
   actual APK R8 receipt proves otherwise. Check actual DEX descriptor
   after full build (same package/method name; String, char[], boolean,
   int -> int[]).
6. Run exact existing R1/R2 integration tests after module addition; include
   new emoji-specific host/NDK tests below. Normal BuildConfig false
   remains original parser, QA true permits selection. Root should stage
   only enumerated source paths, not intentionally absent selective files.

## Verified host and Android ELF receipts

```sh
PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r3-emoji/check_exact_oracle.py
PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r3-emoji/check_production_bridge.py
bash Tools/rust-migration/r3-emoji/check_android_emoji_link.sh
# Host timing only:
R3_EMOJI_BENCHMARK=1 PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r3-emoji/check_production_bridge.py
```

Exact isolated Java oracle: 158,257 cases, 167 table entries; canonical
output SHA256 `f1c430ed8146c7ea0ef931f27d6d45e9e7dfb49da39b9dbfedc9f07137e443d8`.
Same algorithm now referenced from the actual production Rust file.

Production host integration: exact extracted current Emoji owner method,
exact original method as oracle, new complete Java bridge source and C/JNI/
Rust ABI. Scoped Java source/target 17 compile with API36 android.jar on
JDK21 (source extraction uses stubs for unrelated Android class portions;
not a whole-app compile). Original method body equivalence is mechanically
checked before running.

| Build mode | Actual owner cases | Exact raw JNI wire cases | Decoded cases / conservative fallback | Assertions |
|---|---:|---:|---:|---:|
| QA true, ABI1 capability present | 158,281 | 158,276 | 158,246 / 30 | 791,402 |
| QA true, ABI absent | 158,281 | n/a | legacy fallback | 158,304 |
| QA true, ABI2 mismatch | 158,281 | n/a | legacy fallback | 158,304 |
| QA true, ABI1 symbol absent | 158,281 | n/a | legacy fallback | 158,304 |
| QA false, ABI present | 158,281 | 158,276 (direct test only) | 158,246 / 30 | 791,402 |

All actual owner outputs equal exact Java including both null and non-null
counter inputs, malformed UTF-16, signed overflow, modified table,
short/plain selection, dense/long/bounds, injected malformed result,
linkage errors and mutable sequence fallback. QA false actual owner never
calls selector (direct native fixture check does not mean app uses it).

Android NDK 27.2.12479018 r27c; Rust 1.99.1; min API24. Actual Android C JNI
compiled and linked against exact standalone Rust module with
`panic=abort`, aggregate-style prelink, existing production export map,
GC sections and 16KiB page-size linker flags. 4 architectures
(arm64-v8a/armeabi-v7a/x86/x86_64) × four capability modes = **16 successful
shared ELF links**, 52 LOAD segments at >=16KiB and congruent offsets.
JNI symbol exported, Rust ABI symbol local and defined in present/mismatch
builds, weak undefined in absent/no-capability files. This is an isolated
Android link test: no full aggregate archive, libtmessages, APK or real
Android execution claim.

## Full production-owner host benchmark (including selection + map snapshot)

Linux host, Java21, same synthetic fixtures per mode, 13 samples per mode,
round-robin order, warmup, JNI marshaling and decoded range construction
included. Concurrent host workers add variance.

| Fixture | Exact legacy median / p95 ns | Actual QA owner median / p95 ns |
|---|---:|---:|
| Plain short | 189.6 / 230.6 | 23.3 / 31.5 |
| Mixed short | 195.2 / 215.1 | 182.5 / 225.1 |
| Long low-density | 71,740.2 / 86,098.5 | 44,336.4 / 74,650.6 |
| Long dense | 64,837.5 / 120,727.1 | 80,573.0 / 211,850.9 |

Long low-density median ~38% lower on host. Dense input measured slower
even though fixture selects legacy, so no default activation; common plain
short speed is principally Java algorithm improvement, not Rust. Device
trace and physical Android span/render parity remain required. Default
ordinary app behavior is unchanged deliberately.
