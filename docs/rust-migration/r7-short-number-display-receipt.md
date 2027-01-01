# R7 fixed-locale counter display — preserve rounding and suffix semantics

`LocaleController.formatShortNumber` used a builder of `K` characters and
`String.format(Locale.US, ...)` to print already-computed integers. The actual
Java owner now tracks suffix length numerically and appends the same ASCII
integers/decimal/suffix directly. The original rounded-array double arithmetic,
assignment, zero/null/short-array behavior, negative values, and original
suffix policy (including two Ks→M and three Ks→KKK) are unchanged.
`AndroidUtilities.formatWholeNumber` replaces only the pure, fixed-English
`%s%s` presentation of the already-formatted integer count and suffix with
string concatenation. The floating-point `%.1f%s` formatting branch, exact
float arithmetic, public mutable suffix array reads (including null elements),
and other display logic remain unchanged. No playback, account, protocol,
localization, security, or persistence behavior is changed.

## Evidence

Pinned T32 `c350160e9194215f36eabc895b7c34a916b4791c`, original LocaleController
blob `559fa8e82e420869934a2668ac762b0916fa14f0` and AndroidUtilities blob
`a647acc3f979a871a41b2ac690b3a7af233af34f`. The run script directly extracts
both original source methods and current production source methods. Both
whole-number paths use the same current `formatCount` so that the earlier
R6 optimization is not counted twice. The extractor additionally asserts
that the entire original whole-number method text differs by exactly the
single `%s%s` return replacement.

`Tools/rust-migration/short-number-r7/run.sh --bench`: **9,278,707 exact
assertions** passed over all counters -10,000..1,000,000, 200,000 randomized
full signed-int counters and divisor variants, threshold/extreme values,
rounded-array null/mutation/tail-preservation and length-zero exception,
mutated suffix array values including null, and seven default locale settings.
The test-only real Rust JNI comparator is checked for short-counter outputs
and rounded mutation alongside exact original Java and current Java. No user
data is accessed.

## Host measurement

JDK 21 / Rust 1.99.1; warmed/interleaved synthetic batches of 1,000 labels
(400 samples) with JVM per-thread allocation accounting. Times per label:

| Case | Original median µs | New median µs | Original p95 µs | New p95 µs | Original/new JVM bytes |
|---|---:|---:|---:|---:|---:|
| Short counters | 0.372 | **0.064** | 0.421 | 0.103 | 604.9 / 97.7 |
| Whole mixed integer/float | 0.642 | **0.612** | 0.782 | 0.766 | 621.3 / 579.4 |
| Whole integer branch specifically | 0.219 | **0.102** | 0.262 | 0.144 | 443.8 / 195.8 |
| Short Rust JNI comparator | — | 0.296 | — | 0.347 | — / 52.8 |

The actual short-counter Java path improves median ~5.81× and reduces JVM
allocated bytes ~84%. Its 20-label synthetic benchmark is 1.592→0.101 µs/label.
The whole mixed workload changes only the integer branch and shows proportionally
smaller improvement; the integer branch itself improves median ~2.15×.
Rust JNI loses to Java direct at median; no new runtime ABI/dependency/flag or
native code is integrated. Device rendering and energy use remain unmeasured.
