# R8 display match — exact null/empty/UTF-16 case rules, bounded prefix work

The original `AndroidUtilities.indexOfIgnoreCase(String,String)` searches
with `Character.toLowerCase(char)` one UTF-16 code unit at a time, repeatedly
folding the first needle unit and checking bounds. The actual owner now hoists
the folded first needle unit, uses exact ASCII lowercase arithmetic only for
code units below 128, and calls the same Java `Character.toLowerCase(char)`
for every other code unit. It deliberately does not use String locale folding,
Unicode code-point folding or `regionMatches(true)` with different equality
rules. The original empty-string guard and null exception behavior are kept.
No `fromIndex` overload existed. First match index is preserved.

Normal short label queries allocate no folded strings or prefix tables. For
long needles (16..8192 UTF-16 units in an origin of at least 128 units),
only when observed repeated-prefix comparisons exceed the origin length does
the owner switch to a linear KMP scan starting after the already-tested
candidate. Its temporary folded needle and prefix table are bounded to about
48 KiB plus array headers; larger needles retain the allocation-free scan.
No persistent locale, account or user-text cache is introduced. The function
is used by sticker/title/name display matching and does not change access
control, accounts or data persistence.

## Exact host qualification

`Tools/rust-migration/ignorecase-r8/run.sh --bench` extracts the frozen T32
source block (`c350160e9194215f36eabc895b7c34a916b4791c`, Java blob
`a647acc3f979a871a41b2ac690b3a7af233af34f`) and actual current production
block. **6,865,490 exact assertions** passed: all BMP code units in four
contexts, every supplementary Unicode scalar value (surrogate-unit semantics),
50,000 randomized/malformed UTF-16 pairs, six changed locale defaults,
null/empty pairs, special case-folding samples, and adversarial repeated-prefix
and 8191/8192/8193 needle-boundary cases. Real host Rust JNI consumes the same
Java-folded UTF-16 values; it cannot substitute a Unicode table from another
runtime. No actual usernames, stickers, messages or account data were used.

## Host measurement

JDK 21 / Rust 1.99.1, warmed/interleaved synthetic query/title pairs. The
short workload uses fictional short mixed-script labels and varied hit/miss
queries; the long workload intentionally includes adversarial repeated
prefixes mixed with long synthetic strings. Neither is a device measurement.

| Synthetic workload | Original median/p95 µs per pair | Actual adaptive Java median/p95 | Rust JNI median/p95 | Original/new JVM bytes per pair |
|---|---:|---:|---:|---:|
| 1,000 short pairs | 0.156 / 0.257 | **0.081 / 0.145** | 0.342 / 0.526 | 0.7 / 0.7 |
| 60 long mixed/adversarial pairs | 223.071 / 361.792 | **3.412 / 7.729** | 6.565 / 13.939 | 11.7 / 155.7 |

The actual short path improves median ~1.93× without additional measured
JVM allocation; long adversarial corpus improves median ~65× with rare
bounded prefix-table allocations. JNI includes input pre-folding and costs
more time and allocation than Java. Thus no new native runtime path, symbol,
dependency, package size or feature flag is introduced. Host measurements
cannot establish global app, device UI, or battery speedups.
