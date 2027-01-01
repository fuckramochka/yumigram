# R7: music cold-load reference parsing disposition

`MusicLibraryController.load` constructs an ordered set of saved/recent/
playlist/favorite message references, skips current MessageObject cache hits,
then groups the missing refs by dialog/message before requesting batched
SQLite storage. The old loop allocated a split array and substrings for each
missing reference via `ref.split(":")`. This work happens before the existing
storage request and can therefore affect UI response for a large cold library.

Use one reusable long pair and bounds-checked character-range parsing. No
valid or invalid reference takes an exception, substring or split array
allocation in the new parser. It preserves platform Unicode decimal digit
interpretation by using the same Character.digit(char,10) semantics as
Long/Integer.parseInt, handles both sign characters and negative accumulation
to exact MIN_VALUE/MAX_VALUE, and preserves String.split's removal of trailing
empty segments. The third and later components remain opaque (as previously);
the storage result still must satisfy `allowed(m)` and exact
`key(m).equals(expectedRef)`. Existing cache checks, grouped map insertion
order, duplicate dialog/message normalization, account ownership, SQLite
lookup, favorites/recent order and callback delivery all remain unchanged.

## Qualification and native disposition

`Tools/rust-migration/r7-music-reference/run.sh` compiles actual current
MusicReferenceParser and extracts exact old and current owner map-assembly
methods from immutable f04ace45 and current controller. The isolated Rust
prototype remains a test-only artifact: bounded UTF-16 corpus packing,
exact signed ASCII numbers and explicit non-ASCII fallback to Java; no
production JNI source, export, build flag or app wiring.

31,548 exact old-vs-Java and old-vs-Rust/fallback parse assertions passed,
including all BMP decimal digits recognized by the platform, malformed
delimiters, signs, numeric overflows, supplementary/surrogate chars,
trailing empty segments, 10,000-leading-zero numbers and randomized cases.
Exact extracted old/current controller map assembly compared with
duplicates, normalized collisions and cached skips. Native result and Java
maps matched in the synthetic benchmark.

Actual HotSpot allocation counter and three fresh JVM measurements (25
warmups, 61 paired samples, fixed-seed randomized backend order for each
size). Complete extracted controller map assembly included, same synthetic
uncached refs for all backends; Rust includes Java UTF-16 packing, JNI copies,
native result array, and Java map assembly.

| Synthetic missing refs | Old Java median | Direct Java median | Rust batch + JNI median |
|---|---:|---:|---:|
| 1,000 | 0.764–0.895 ms | 0.460–0.589 ms | 0.352–0.628 ms |
| 10,000 | 2.483–2.699 ms | 1.471–1.596 ms | 2.009–2.213 ms |
| 50,000 | 31.129–33.671 ms | 18.459–20.229 ms | 19.322–23.883 ms |

| Synthetic missing refs | Old Java allocation | Direct Java allocation | Rust batch + JNI |
|---|---:|---:|---:|
| 1,000 | 427,640 B | 171,672 B | 278,088 B |
| 10,000 | 4,237,968 B | 1,678,016 B | 2,762,440 B |
| 50,000 | 21,516,000 B | 8,716,288 B | 14,222,800 B |

Direct Java is the better default, reducing measured Java allocation by ~60%
and the larger synthetic cold-load CPU work by ~38–45%. The Rust path offers
no consistent advantage over the direct Java parser and allocates more, so
do not connect its test JNI to production. These are synthetic host maps,
not physical-device SQLite, app startup, RAM or end-to-end library timings.
The recent cache is capped at 200 entries; larger cases represent synthetic
combined saved/playlists, not an observed user library.
