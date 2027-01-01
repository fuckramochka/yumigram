# R4 — pure rich-text style segment composition

**Production owner insertion prepared, QA-only native capability.**
No default behavior changes, full app APK/device performance claims, or
Android span/renderer replacement.

## Exact actual source and candidate

At baseline `f04ace45b68add2621f5ff475fdb7a090ba56f4c`, the actual
`TMessagesProj/src/main/java/org/telegram/messenger/MediaDataController.java`
dispatcher `getTextStyleRuns` uses a legacy algorithm for <=100 source
entities and `getTextStyleRunsSafe` otherwise or when legacy returns null.
The safe method validates null/length/offset, clamps ranges against UTF-16
text length without overflow, ignores custom emoji and classifies
TLRPC entities into TextStyleRun flags + optional actual URL object.
After classification it sorts 2*n boundaries and scans all n entity runs
for every segment, up to roughly 2*n^2 checks at n=1000. Its output caps at
1000 runs; the existing source clears the whole output if it exceeds cap.
This is a valuable pure batching boundary for long or heavily formatted
chat/draft text, not a reason to replace styling ownership.

The only change to `MediaDataController.java` is an eight-line optional
QA guard inserted AFTER Java validation/classification and BEFORE the
existing segment loop. Existing method body (including stable sort,
source entity flags, classification, URL object selection and all
legacy/fallback behavior) is mechanically verified intact. Java calls
the Rust helper only if `BuildConfig.YUMI_CORE_QA_EXPERIMENT` and at least
128 classified rows. The existing small legacy and all ordinary build
paths remain unchanged. Source lists up to 1000 rows only.

- `TMessagesProj/src/main/java/org/telegram/messenger/TextStyleRustBridge.java`:
  packs already-classified ranges as [start,end,flags,canonical URL row].
  Canonical row uses Java IdentityHashMap, preserving actual Java reference
  identity rather than string/URL equality or source ID. No actual message
  text, URL values, user/account identity or TLRPC data leave Java. Native
  returns ordered primitive segments; strict decoder validates range,
  caps, flags, canonical object identity, ordering, exact length and
  nonredundant merge boundaries. On invalid or unavailable native result
  continue original Java source. Actual Android span/drawable installation
  and Java plugin/public APIs are untouched.
- `TMessagesProj/jni/yumi-core/src/style_runs.rs`: bounded Rust event
  sweep; source stable start order is preserved, ends sorted by (end,row).
  Active flags tracked with reference counts, URL heap uses greatest
  active start and earliest stable source row for ties. Inactive URL
  elements lazily discarded. Merge only contiguous equal flags and
  canonical Java object identity. Zero flags still emit segments if an
  entity is active, gaps omitted, >1000 output runs returns same cleared
  result. Fallible allocation for <=1000 end indexes and URL nodes,
  caller-owned output, no retained state.
- `TMessagesProj/jni/rust-bundle/src/style_runs_bridge.rs`,
  `TMessagesProj/jni/yumi-core/include/yumi_style_runs_bridge.h`,
  `TMessagesProj/jni/yumi-core/bridge/yumi_style_runs_jni.c`: optional
  versioned weak ABI cap <=1000 rows, exact caller output capacity 4002
  i32 units, header STY1 + count. Version 1 and explicit capability
  checked separately. Old/incompatible archives fall back; malformed
  output cannot mutate Java source or partially apply a result. JNI
  copies/release synchronously; no native callbacks/retained pointers.
- `Tools/rust-migration/r4-style/`: host exact-owner/source oracle,
  Java equivalent algorithm control, actual Rust C/JNI/Java decoder,
  fallback and Android ELF test.

## Source and host correctness evidence

Commands:

```sh
R4_STYLE_CASES=1000 PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r4-style/check_style_bridge.py
R4_STYLE_CASES=1000 R4_STYLE_BENCHMARK=1 PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r4-style/check_style_bridge.py
bash Tools/rust-migration/r4-style/check_android_style_link.sh
```

Pure Rust unit tests 5/5 (stable URL + flags, duplicate identity merge,
gaps + zero flags, invalid input, cap clear). Extracted exact Java
dispatcher/safe/legacy methods SHA-256
`1c514fac88e309cd1190c969aa945f2ea6a03bdabe0cd849cc50aa904590f4a6`.
Host scope compiles actual Java bridge + exact owner method sources with
JDK21 source/target17 and API36 android.jar; TLRPC and TextStyleSpan
fixture stubs derive source entity types and actual TextStyleRun data
and merge logic, not the full Android class graph. The fixture extracts
the **exact Java classifier prefix** for raw native differential,
not a second handwritten entity classifier.

| Mode | Actual owner cases | Assertions |
|---|---:|---:|
| QA true, ABI1 capability present | 1,268 | 1,089,067 |
| QA true, ABI absent | 1,268 | 908,678 |
| QA true, ABI2 mismatch | 1,268 | 908,678 |
| QA true, ABI1 missing optional symbol | 1,268 | 908,678 |
| QA false, ABI present | 1,268 | 1,089,067 |

Repeated full run with same results. Includes exact actual dispatcher
results, exact safe results against both Java sweep control and direct
native wire/decoder, actual URL object reference comparisons, original
offset/length immutability, stable equal-start ordering, duplicate same
object identity, null entities, malformed negative and overflow offsets/
lengths, all defined source entity types, UTF-16 surrogate interior,
allowedFlags=0 and mixed masks, 0/1/99/100/101/127/128/129/256/512/999/
1000/1001 entities, segment cap clear, malformed native wire and absence.
No user text or URL data used.

Isolated Android NDK 27.2.12479018 r27c, Rust 1.99.1, API24. Exact C JNI
and Rust bounded style module link using aggregate-style prelink and
production exports.map. **16 actual Android shared ELF links passed**:
4 architectures (ARM64/ARMv7/x86/x86_64) × present, absent, mismatch,
v1 missing capability. 52 PT_LOAD segments >=16KiB and congruent
offsets. Java native entry export present; native kernel local/defined
when present/mismatch and weak undefined when absent. Full tgrust,
libtmessages, APK/device runtime not established by isolated links.

## Host complete-path performance and memory evidence

Linux host, OpenJDK21, Rust1.99.1 -O, JNI C -O2. 11 observed round-robin
samples per mode, warmups, synthetic fixture mix of low overlap, deep
overlap, stable unique ranges and malformed inputs. Each call measures
actual Java dispatcher/classification + candidate selection + JNI and
decoded Java objects. Java sweep control uses the same input pack/
decode with equivalent event algorithm in Java.

| Entity list size | Run 1 median legacy / Rust JNI / Java sweep (µs) | Run 2 median legacy / Rust JNI / Java sweep (µs) | Run 2 p95 legacy / Rust JNI / Java sweep (µs) |
|---:|---|---|---|
| 100 | 91.02 / 87.45 / 89.63 | 81.71 / 74.67 / 60.57 | 217.54 / 101.38 / 106.22 |
| 128 | 79.31 / 58.72 / 58.72 | 45.45 / 37.51 / 35.12 | 76.64 / 233.38 / 60.98 |
| 256 | 244.71 / 49.20 / 55.91 | 140.78 / 29.74 / 36.61 | 229.40 / 57.64 / 53.28 |
| 512 | 720.70 / 125.32 / 129.76 | 434.97 / 79.76 / 89.34 | 1020.13 / 486.81 / 177.03 |
| 1000 | 1878.41 / 255.72 / 257.47 | 1951.09 / 207.48 / 193.83 | 2235.32 / 294.01 / 289.61 |

Counts per sample 512/512/256/128/64 respectively. Other build workers
on shared host caused substantial variance; 100 path is actually legacy
in all ordered modes, so variation there is measurement noise. At 256+
the algorithm is robustly faster on this host, approximately 4.7–9.4x
median versus the quadratic source. Java sweep nearly matches Rust;
algorithmic gain is the primary benefit, not the language. Rust p95
varied at 128 and 512, so the experimental threshold requires device
qualification before enabling by default.

Run 2 Java thread allocated bytes/call from JDK ThreadMXBean (native
heap and PSS excluded):

| Entity list size | Legacy | Rust JNI | Java sweep |
|---:|---:|---:|---:|
| 100 | 20,446 | 20,446 | 20,446 |
| 128 | 16,190 | 15,182 | 19,594 |
| 256 | 31,012 | 30,010 | 49,170 |
| 512 | 60,960 | 58,964 | 82,128 |
| 1000 | 111,208 | 96,436 | 126,954 |

Java-side allocation ~13.3% lower at 1000 vs legacy, but Rust/C also
use temporary bounded buffers (on 64-bit requested storage up to ~40
KiB for end indexes, URL heap and C output, plus potential JNI copy
<=16 KiB, allocator rounding excluded). Total application RAM or battery
benefit is **not** established by this Java heap counter. No persistent
native data cache.

## Root integrator: shared insertion instructions

- Add `pub mod style_runs;` to `TMessagesProj/jni/yumi-core/src/lib.rs`.
- Add `mod style_runs_bridge;` to `TMessagesProj/jni/rust-bundle/src/lib.rs`.
- Add `yumi-core/bridge/yumi_style_runs_jni.c` to existing tmessages
  CMake sources beside other optional bridges.
- Add `style_runs_v1` to expected **new archive** required export list in
  `TMessagesProj/jni/prebuild/build_rust_bundle.sh`. Existing wildcard
  `yumi_core_*` retention covers it. Existing ABI1 version remains;
  optional missing symbol intentionally falls back.
- Existing messenger.* native R8 rule covers TextStyleRustBridge
  projectNative(int[]) -> int[]. Verify DEX descriptor after actual R8.
- Keep ordinary BuildConfig false; actual QA mode true only for isolated
  test and future physical benchmark. Use same source/signature, actual
  Android spans/text visual and accessibility comparison, long/short
  representative rich text, exact URL click destination identity and
  spoiler styling/allowed flags, source mutation, language/custom emoji
  and fallback smoke. No URL values or actual message contents logged.
- Select native only where complete device path improves CPU/frame
  pacing and memory safely versus both legacy and Java control.
  Do not delete the Java legacy/fallback path.
