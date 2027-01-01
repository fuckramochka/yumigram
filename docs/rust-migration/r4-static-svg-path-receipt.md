# R4 — exact bounded static SVG path parser

Baseline `a36da553abe3087e643c62824c9af9ecae7902dd` (R3). The actual path owner
is `StaticSvgPrimitives.visit`: it obtains the `d` attribute of an already
validated static SVG path and calls `StaticSvgPath.read`. The existing source
runs a permissive regex token scan, allocates token substrings and a regular
expression matcher per gap, then parses/boxes each coordinate. Local preview
runs on the existing `Utilities.globalQueue`; this slice reduces repeated
parse/temporary-object work for dense SVGs, not a demonstrated global app
FPS, startup, or battery hotspot.

## Safety, ownership and compatibility

- The XML/SAX `StaticSvgGate`, subsequent DOM parser, path/scene caps,
  `StaticSvgPrimitives`, actual `StaticSvgCanvas` Android `Path`/Paint owner,
  file/attachment access controls and account/lifecycle checks remain exactly
  unchanged. No new XML implementation, external resource lookup, entity
  expansion, relative commands, fill/style support or renderer.
- Bounded UTF-16 input 1–4096 code units, at most 128 commands, only existing
  `M L H V C Q Z`, exact arity and open/drawn state. Exact prior Java greedy
  decimal token format (optional sign, 1–5 integral/fraction digits), ASCII
  separator/comma/adjacency rules, and trailing `String.trim()` ASCII control
  semantics. Native f32 parse retains raw IEEE bits, including negative zero,
  finite and abs ≤4096. Some numerals just above 4096 round to f32 4096 in
  `StaticSvgPath` as before; the existing actual document SAX gate separately
  rejects original double numeric values greater than 4096. This distinction
  remains intentional and tested.
- Optional `yumi_core_svg_path_v1` ABI-v1 export receives a JVM-owned UTF-16
  snapshot via normal `GetStringChars`, writes at most 896 local C scratch
  int32 entries (flat ASCII command and raw f32 bits). Native rejects invalid
  pointers, alignment, overlap and lengths; no pointer/object escapes, no
  allocated Rust output transfer or persistent state. On rejection no partial
  output is published. Java decoder independently validates command allowlist,
  arity, open/drawn state, count/length, finite/4096 cap and returns immutable
  lists identical to the existing contract. Invalid native output or missing
  symbols falls back to the unchanged Java parser; malformed input retains the
  original `SAXException` behavior (including null `NullPointerException`).
- Existing `StaticSvgPath.read(points)` selects the Rust path only through
  `BuildConfig.YUMI_CORE_QA_EXPERIMENT`. Normal builds remain Java. The
  package-private explicit selector is for testing, not a setting or native
  security bypass. The host script asserts the exact legacy parser method body
  has not changed, and compiles the actual unchanged R3 SAX/DOM owners from
  the exact baseline. This is a QA-only candidate; device acceptance required.

## Final exact host evidence

`Tools/rust-migration/check_svg_path_r4.sh` snapshots all candidate sources,
compiles exact R3 prior Java classes (renamed only for side-by-side test),
actual production Java/C/Rust R4 code; isolated exact R3+SVG fat-LTO Rust
aggregate/prelink with the original ABI glue; real JNI; and separate JVMs
`-Xcheck:jni`. Rust/Cargo1.99.1, OpenJDK21 runtime/compiler with Java17
source/target flags because this host lacks `--release 17` ct.sym, official JNI
headers, C `-O3`, deterministic seeds. Mandatory present-mode probe ensures
actual native result; ordinary/default and explicit selector tested separately.

| Mode | Cases (accepted/rejected) | Assertions |
|---|---:|---:|
| Actual new native, QA default on | 504,579 (34,984 / 469,595) | 11,339,057 |
| Exact old R3 ABI-v1 without SVG symbol | 2,147 (430 / 1,717) | 69,201 |
| Absent ABI/archive symbols | 2,147 (430 / 1,717) | 69,201 |
| Mismatched ABI, aborting native symbol never called | 2,147 (430 / 1,717) | 69,201 |
| No JNI library loaded | 2,147 (430 / 1,717) | 69,201 |
| Actual new native, ordinary default off | 2,147 (430 / 1,717) | 134,073 |

Full present run compared **3,868,288 exact raw Float coordinate values**,
selected public/explicit conversion parity, every UTF-16 unit in both a
separator and a trailing position, valid/random/mutated numeric grammar,
100,000 fractional suffixes on each sign around the cap, 128/129 command
limits, 4096-unit limit, immutable command/coordinate lists, rejection of
malformed native wire, NaN, infinity, invalid command and cap. Two direct Rust
unit tests pass source semantics and C boundary rejection. Same original
SAX/DOM pipeline compared 18 complete scenes per mode, including many-path
budget, mixed commands, invalid malformed/relative paths, bad numeric cap,
XML controls and external entity rejection. No actual files/network accessed.

## Paired host cost including the JNI bridge and whole XML scene

Actual Java baseline and Rust-selected `StaticSvgPath.read`, complete decode
and Java allocation included. Counterbalanced samples in one JVM, fixed
768MiB heap; 250 warmups/400 pairs for paths, 150/200 for complete scenes.
Per-thread allocated bytes exclude native allocation; synthetic local input,
no Android render/device timing and no global application speed claim.

| Path commands | Java median/p95 µs | Rust median/p95 µs | Java allocated bytes |
|---:|---:|---:|---:|
| 2 | 19.91 / 60.02 | 5.33 / 11.20 | 3,584 → 488 |
| 16 | 36.76 / 119.50 | 4.68 / 12.27 | 26,304 → 2,864 |
| 64 | 211.66 / 276.46 | 18.48 / 23.81 | 107,512 → 11,200 |
| 120 | 227.22 / 421.74 | 19.44 / 30.94 | 199,816 → 21,216 |

The actual `StaticSvgPrimitives.read` whole scene timings include the existing
SAX validation, DOM construction and complete immutable scene construction:

| Scene | Java median/p95 µs | Rust-path median/p95 µs | Java allocated bytes |
|---|---:|---:|---:|
| One medium path | 1206.60 / 2304.37 | 1136.79 / 2162.00 | 312,696 → 289,232 |
| One dense path | 728.49 / 1187.46 | 608.98 / 1080.38 | 1,217,928 → 1,039,328 |
| Three dense paths | 1965.71 / 2353.08 | 1371.63 / 1806.86 | 2,801,608 → 2,350,216 |

Observed median reduction ~6%, ~16%, ~30% for these scenes (path-only much
larger; XML accounts for other work). Host load/JIT/cache variation means
not extrapolating to Android. Native bitmap/Path drawing was not timed.

## Integration markers and remaining gate

Register `pub mod svg_path;`, build `yumi-core/bridge/svg_path_jni.c`, preserve
optional strong `yumi_core_svg_path_v1` in the existing `yumi_core_*` aggregate
prelink/qualification manifest, and keep the single JNI method
`org.telegram.messenger.yumigram.media.StaticSvgPathNative.nativeRead(String)`
from R8 obfuscation. Standalone header: `svg_path_bridge.h`. The user-visible
attachment owner, file access policy, Android path renderer and locales are
untouched. This slice is independent of the other R4 optional kernels.

Actual `StaticSvgRustInstrumentedTest` source compiled against Android API36
plus AndroidX monitor/JUnit. Run on isolated ARM64 candidate with
`-e yumiRustSvg present -e yumiRustSvgQa true` and matching archive, then a
baseline/old archive `absent`/ordinary `false` configuration. Direct native
probe and actual `StaticSvgCanvas.render` compare path results and expected
synthetic bitmap pixels, and reject malformed scenes/external entities.
Instrumentation execution, signed APK real device smoke, pixel parity beyond
those fixtures, real memory/PSS and local-preview timing remain **not run**.

Frozen production source SHA256 hashes:
- Rust `svg_path.rs` `a5a32d77580b786d964633aedb18e98b04311e0090bbb3ed19f3596627f32292`
- C `svg_path_jni.c` `2e923b15106e2052ca4d5551b53ed760c7282e83f63a028ebb6acd7fcfc7f4e3`
- C `svg_path_bridge.h` `14997def2460cbc1f6df70bf20697d17803b0c2425e0ee37b1e4ccfddfa6cea0`
- Java `StaticSvgPath.java` `46702f43bc2275b2c286fd355ec733639c7887bcfd81c726bce3ecfd2187dc2f`
- Java `StaticSvgPathNative.java` `aeb9b1db15c0ad435e0be6a8aacbab14d39547e5bc0eda5f1e4d6d5922dae44c`

### Scoped Android ELF qualification

Final immutable-source rerun with
`SVG_BENCHMARK=false SVG_NDK_ROOT=<android-ndk-r27c>` completed **exit 0**. All
six JVM modes and both Rust unit tests passed again. NDK27.2.12479018 real
API21 clang, actual isolated R3+SVG aggregate, full Rust fat LTO and existing
prelink/localization, original export map, `--no-undefined`, 16 KiB page
alignment, synthetic lifecycle anchor for existing strong archive reference.
**12/12 scoped shared ELF links passed**, present/absent/mismatch for all four
`aarch64-linux-android`, `armv7-linux-androideabi`, `i686-linux-android`,
`x86_64-linux-android` targets. Each present prelinked archive retained
`yumi_core_svg_path_v1` as a global definition; each shared ELF exposed the
single expected JNI method and hid the internal native symbol; absent modes
had the correct weak undefined symbols. All 40 PT_LOAD segments checked
16 KiB alignment-compatible. This is isolated crosslink evidence, not a full
Android application or on-device execution receipt.
