# R4 — prepare local registry search once; retain Java ownership

## Decision

Do not move this search path into Rust yet. `YumiSettingsRegistry.search` scans only 20 actual registry entries; the previous Java implementation recalculated query normalization/transliteration/keyboard conversion and tokenization for each entry, and recomputed ranking scores repeatedly inside its comparator. The tested Java candidate prepares the query once, lazily derives term and query words/transliterations, computes each result's score once, and uses stable `List.sort` to preserve equal-score declaration order.

The actual production change is limited to `YumiSettingsRegistry.search` and its private helpers. The public standalone `matches(String,String)` used by other UI/plugin callers remains unchanged. No persistent title/locale, account, chat, plugin, preference, or search index is introduced. Java's `Locale.ROOT` lowercase, UTF-16 indexing, exact keyboard layout maps, transliteration/empty-sign behavior, Unicode regex `Pattern.split`, stop words, edit distance and score constants remain the owners of behavior. Each invocation obtains current localized labels as before.

## Exact host qualification

Frozen baseline T32 commit `c350160e9194215f36eabc895b7c34a916b4791c`; exact original Java blob `c197ee71e72914efcd6adf5f157c224c4b1a57b1`. The direct source extractor includes key prefixes added by production `add()`, not just the alias literals. Actual resource labels cover EN/RU/UK/DE. It compares matches, exact integer scores and stable ordered row IDs for 5,031 deterministic queries (1,276 EN + 1,226 RU + 1,245 UK + 1,284 DE), including keyboard-layout errors, typo/transposition, empty/sign queries, stop words, mixed scripts and malformed UTF-16 code units. Native prototypes run through real host JNI against the same Java-prepared UTF-16 corpus; invalid/truncated wire inputs are rejected.

- Reproducible harness: `Tools/rust-migration/settings-search-r4/run.sh`.
- 618,825 exact assertions, including current production private matcher, scorer and public search ordering, passed.
- Existing production registry route check passed 80/80.
- Existing empty-transliteration regression check passed 88/88.
- No Android APK/device execution for this R4 change at this receipt.

## Host performance

JDK 21 / Rust 1.99.1; 600 measurements at actual 20 entries, warmed up, interleaved query/mode order; JVM per-thread allocation accounting. The cold native prototype includes corpus preparation and JNI wire construction, cached native and cached Java are best-case comparators only (not proposed app caches). All times are host microseconds, not Android timings.

| 20 actual rows | Median µs | p95 µs | Median allocations, bytes |
|---|---:|---:|---:|
| Original exact Java oracle | 365.01 | 753.83 | 426,008 |
| Cached Java prototype | 34.02 | 64.93 | 8,584 |
| Cached Rust JNI prototype | 87.23 | 183.42 | 10,136 |
| Java full corpus prep each query | 351.64 | 643.70 | 253,912 |
| Rust full prep + JNI each query | 497.28 | 902.37 | 612,552 |
| **Actual nonpersistent production Java** | **180.20** | **338.11** | **110,096** |

The production extraction is ~2.03× faster at median, ~2.23× at p95 and ~74% lower JVM allocated bytes per search at the actual row count. Repeated synthetic 200/1000-row corpora are stress diagnostics only, not existing user/device data. The cached Rust comparator loses to cached Java, and cold Rust loses to the original baseline. Therefore this change adds no Rust symbol, dependency, package size, persistent index or new release toggle. The separate Rust matcher is retained as a test-only negative experiment.

Device UI frame timing, battery, end-to-end Android language changes, and application startup are unmeasured; do not infer global app acceleration or production APK performance from this host fixture.
