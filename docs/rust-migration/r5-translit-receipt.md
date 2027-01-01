# R5b — preserve mutable transliteration owners, avoid per-character allocation

Production `LocaleController.getTranslitString` is used across many local
search/contact/name paths. The original implementation allocates a one-unit
substring for every UTF-16 unit and eagerly builds output even when no mapping
changes the text. The new private `TranslitKeyCache` holds only predetermined
alphabet keys (896 fixed one-unit strings), not user text, query results,
accounts, or locale data. Lookup priority remains common map then Russian map;
all mutable HashMap entries, even plugin-added keys, remain authoritative.
For ordinary non-English-only mode, allocate the builder only at the first
mapping and append unchanged spans in bulk. No-map nonempty output retains a
distinct immutable `String` result; empty output uses the original empty
builder behavior. Nonstandard HashMap subclasses still receive the exact
legacy substring path, preserving custom `get()` behavior and lookup count.
The `onlyEnglish` casing, fallback, transliteration, and locale branches are
otherwise untouched; this does not change the existing validation behavior.

## Evidence

Frozen T32 `c350160e9194215f36eabc895b7c34a916b4791c`; exact old
LocaleController Java blob `559fa8e82e420869934a2668ac762b0916fa14f0`.
`Tools/rust-migration/translit-r5/run.sh --bench` builds exact original and
current owner methods, plus isolated sparse-lookup Java and Rust prototypes
from the original map literals. **2,172,981 assertions passed** using all 65,536
BMP UTF-16 code units, both Russian map modes, ROOT/US/de/tr/az/lt locale cases,
empty/null strings, supplementary and unpaired surrogates, malformed/fuzzed
sequences, synthetic live-map mutation and HashMap subclass fallback, fixed
cache concurrent first initialization, and real host native JNI single/batch.
Tests never read actual user contacts/names or Android settings.

Host JDK 21 / Rust 1.99.1, interleaved modes after warmup: 800 synthetic
20-string batches and 350 synthetic 1,000-string batches, JVM per-thread
allocation accounting. Median/p95 in µs per row and median allocated bytes:

| 1,000 synthetic names | Median µs | p95 µs | JVM bytes/row |
|---|---:|---:|---:|
| Original Java | 0.683 | 1.091 | 1,100.0 |
| Immutable sparse Java comparator | 0.126 | 0.252 | 64.1 |
| Rust JNI single, immutable comparator | 0.153 | 0.272 | 28.4 |
| Rust JNI batch, immutable comparator | 0.205 | 0.372 | 28.4 |
| Mutable map + fixed cached keys only | 0.360 | 0.588 | 153.4 |
| **Actual mutable-map Java + lazy builder** | **0.204** | **0.374** | **87.8** |

The actual source extraction improves median ~3.35×, p95 ~2.92× and reduces JVM
allocated bytes per row ~92% on this synthetic host corpus. The 20-string run
improves median 0.668→0.275 µs/row. These allocations exclude the fixed lazy
cache's one-time cost and native malloc in the comparison JNI prototype.
Neither sparse immutable lookup nor native prototype is integrated: both
would ignore mutable private-map changes, and native is slower than sparse Java
for this small-string workload. No new ABI symbol, app dependency, native
library, search algorithm, locale change or persistence format is required.
Device frame latency, ART GC, real account search data and Android power use
remain unmeasured; no APK or global application speed claim follows from host
benchmarks.
