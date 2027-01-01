# R3-04 — UTF-16 emoji scan (new isolated candidate)

**Decision: source + host JNI parity demonstrated; ordinary build remains unchanged.**
No Android rendering, frame pacing, battery, or app-candidate release claim.

## Why this boundary

Exact R1 commit `f04ace45b68add2621f5ff475fdb7a090ba56f4c`, source
`TMessagesProj/src/main/java/org/telegram/messenger/Emoji.java`, method
`parseEmojis(CharSequence,int[])` (around lines 409–572), is pure UTF-16
range recognition for ordinary Java Strings. The surrounding methods
`fullyConsistsOfEmojis`, `replaceEmoji` and
`replaceWithRestrictedEmoji` consume those ranges; they separately own
Android spans, font metrics, drawables, performance-tier limits and (for
restricted emoji) account-scoped sticker lookup. **Do not replace those
surrounding owners.** This is a plausible chat/text preparation hotspot,
not yet a device-proven hotspot.

Pure Rust candidate at `Tools/rust-migration/r3-emoji/` accepts raw UTF-16
code units plus the Java code-point membership table and optional initial
counter; emits ordered start/end, exact emoji code units, and final
counter. It preserves Java's absent/initial/nonzero counter semantics,
signed long accumulation, int counter wraparound, incomplete tags,
surrogate interiors, keycaps, selectors, skin tone, regional indicators,
and joiner behavior. This parser is **not** a generic Unicode grapheme
segmenter. Some returned codes are not equal to the original substring:
the Java parser can omit variation selectors. Preserve this.

Conservative plain-text preflight recognizes the absence of all potential
emoji starter/selector units. It is also implementable in Java; the
benchmark includes this control so a rewrite is not credited with a
language-independent algorithmic improvement. The test-only C/JNI
adapter copies Java UTF-16 and decodes packed results into Java range
objects. It is never linked to the app. For production use, design and
review a fresh versioned bounded batch contract instead of reusing the
benchmark ABI. Java's public mutable `EmojiData.dataCharsMap` is the
authoritative membership table (167 unique entries in the baseline);
the benchmark assumes that exact immutable baseline table only.

## Repeatable validation

From repository root:

```sh
python Tools/rust-migration/r3-emoji/check_exact_oracle.py
python Tools/rust-migration/r3-emoji/benchmark_host.py
```

The first script extracts both exact source parser body and Java table
declaration from the pinned Git objects and executes the Java method in a
temporary standalone source launcher. All test input is synthetic. It
checks exact ordered output bytes, not only counts. 158,257 cases passed:
exhaustive 65,536 single UTF-16 code units, curated pair/triple state
combinations, 32k random malformed/valid strings, real Unicode emoji
sequences, long strings, initial counters including I32_MAX and null
counter. 150,252 counter-bearing cases passed additionally through the
actual host Java → JNI → Rust → JNI → Java decoded results, and against the
Java plain-text preflight. Counter-null cases are covered by the pure
differential, not benchmark JNI. The Java exception logger throws in the
test adapter, making any unexpected String parsing exception a test
failure. Unknown mutable/custom CharSequence behavior remains out of
scope; no production selector is proposed until this is reviewed.

- exact Java parser body SHA-256:
  `5ff25b0b855a63a247d38ddaebf84c96580f8396183a5cc440fe2147f612ece0`
- exact Java table declaration SHA-256:
  `289309a9e3cdaa0c76b0dfb91423416c4b2c54b97dfd91610af2386a9224b569`
- canonical Java/Rust output SHA-256:
  `f1c430ed8146c7ea0ef931f27d6d45e9e7dfb49da39b9dbfedc9f07137e443d8`

## Host wall-clock comparison (not Android)

Linux x86_64 OpenJDK 21.0.13.1, Rust 1.99.1 `-O`, host JNI C shim compiled
`-O2`; Java heap 128–256 MiB SerialGC; four warmups, 17 round-robin samples
per mode per scenario. Other build workers were running on the host.
These are observed comparative measurements, not a product speedup
guarantee. Times are ns per parsed String, including the JNI bridge and
decoded range allocations for Rust.

| Synthetic workload | exact Java median / p95 | Java plain control median / p95 | Rust JNI median / p95 |
|---|---:|---:|---:|
| ASCII short (65,536 calls/sample) | 85.0 / 93.8 | 33.7 / 42.1 | 128.6 / 137.0 |
| Mixed short (32,768) | 220.9 / 444.4 | 172.6 / 397.1 | 261.3 / 560.2 |
| Emoji-heavy (4,096) | 3,982.1 / 5,092.8 | 3,976.9 / 7,392.8 | 4,492.0 / 7,813.2 |
| Long mixed (2,048) | 50,301.5 / 83,036.1 | 52,117.1 / 84,602.3 | 28,127.1 / 55,312.8 |

Interpretation: Rust JNI is roughly 44% lower median for this long-mixed
fixture, but about 51% slower for short ASCII and 18% slower for mixed
short. Emoji-heavy is also slower. Java-only plain-text control is about
60% lower median for ASCII short. **Never route all emoji scans through
Rust.** A plain-text Java-only preflight might be the first ordinary
optimization if Android proof supports it. Long mixed UTF-16 is an
experimental selector candidate only; select a length/density policy
from actual phone traces, include Java preflight and legacy controls,
reject JNI if the full owner path is not faster, and keep fallback.

## Required next gates

1. Establish actual `Emoji.parseEmojis` cost and call frequency on same
   A71/ARM64 Android traces during scroll/chat open and sticker search;
   record String vs Spannable versus mutable custom CharSequence types.
2. Validate current Java membership table fingerprint and plugin/API
   contracts, obtain a Java-side immutable snapshot only if ownership
   permits it. No native copy of chat history or cache across accounts.
3. Implement optional, bounded full-message/batch C ABI with fallback on
   missing/invalid version, allocation issue, malformed output or stale
   input. Keep Java/Android spans, drawing, account/user settings and
   plugin facade intact. No per-code-unit/per-emoji JNI.
4. Exact Java/Android `Spanned` parity: current range and code ordering,
   existing AnimatedEmojiSpan and ColoredImageSpan overlap/priority,
   system emoji setting, all performance classes and span limits,
   text-only return identity behavior, emojiOnly counts, ZWJ/RTL/bidi,
   accessibility labels, UI geometry. Compare plain control, legacy,
   optional Rust on exact approved APKs with same device scenarios.
5. Retire neither Java parser nor fallback without passing feature,
   plugin, Android/device, signed package and rollback gates. If physical
   profiling does not prove material end-to-end benefit, keep candidate
   isolated indefinitely rather than adding a native bottleneck.

Follow-on: optional production owner and native ABI sources are now
prepared; see [r3-emoji-production-receipt.md](r3-emoji-production-receipt.md)
for the stricter real owner/JNI/NDK results and shared integration checklist.
The ordinary app remains legacy; historical isolated benchmark above is
retained for comparison.
