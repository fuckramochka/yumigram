# R6 fixed-locale duration/count display — avoid per-label Formatter

The original `AndroidUtilities` duration/timestamp/count display block uses
`String.format(Locale.US/ENGLISH,...)` repeatedly. This serves many media
progress, duration, countdown and list-label callers (73 direct duration
method references at baseline). The actual Java owner now appends exact ASCII
integer digits and minimum width padding without Formatter, compound format
parsing, boxed arguments or intermediate group lists. Public method
signatures, fixed locale, arithmetic division/remainder, negative sign width,
unknown-duration placeholder, hour visibility rules, and comma grouping are
preserved. Default-locale-sensitive `formatFileSize`, floating-point formatting,
playback timing, media data and UI structure are unchanged.

## Qualification

`Tools/rust-migration/duration-r6/run.sh --bench` extracts the exact original
methods from T32 `c350160e9194215f36eabc895b7c34a916b4791c` (original
AndroidUtilities Java blob `a647acc3f979a871a41b2ac690b3a7af233af34f`) and the
actual current production block. **8,668,458 exact string comparisons passed**:

- Every second in [-100,000, +100,000] across all single-duration flag modes,
  full/short/no-hours/timestamp/count variants;
- Counts 0..1,000,000; 100,000 full signed-int random duration/progress pairs,
  targeted shorter pair variants, integer extremes, hour/minute boundaries,
  negative signs and unknown durations, plus wrapper method aliases;
- Seven changed process-default locales (US, ROOT, de, ar, fa, tr, th), confirming
  fixed ASCII output is independent of default locale as before;
- Real host Rust JNI comparator output against the same exact String.format
  oracle, not a claim that the Rust comparator is part of the APK.

No account data, message, media file or playback state was used.

## Host performance (synthetic display labels)

JDK 21/Rust 1.99.1; 800 warmed/interleaved 20-label batches and 400 synthetic
1,000-label batches. JVM per-thread allocations; native malloc not included.

| 1,000 synthetic labels | Median µs/label | p95 µs/label | Allocated JVM bytes/label |
|---|---:|---:|---:|
| Exact original Formatter | 1.115 | 2.094 | 1280.6 |
| **Actual production Java ASCII builder** | **0.074** | **0.162** | **126.8** |
| Rust JNI comparator | 0.192 | 0.386 | 57.8 |

The actual extraction is ~15.1× faster at median, ~12.9× at p95 and ~90.1%
lower JVM allocated bytes per label in this fixture. At 20 labels it improves
median from 1.857→0.185 µs/label. JNI loses to the direct Java owner in median
and p95, so no new Rust symbol, native runtime code, feature flag, or package
size is added. Actual Android rendering, battery, and end-to-end playback
performance remain unmeasured; these host results are not global speed claims.
