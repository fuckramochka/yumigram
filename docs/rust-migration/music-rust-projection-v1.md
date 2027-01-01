# Music Rust projection v1 — gated candidate

The previous `yumi-core::music_index` string prototype approximated Java
Unicode folding and comparator behavior. It was not safe to activate:
Java Locale.ROOT lowercasing is contextual/Unicode-version dependent,
CASE_INSENSITIVE_ORDER has distinctions not captured by scalar ordering, and
String.contains operates on UTF-16 code units including isolated surrogates.

The new v1 boundary leaves Java's existing `snapshot` entirely authoritative:
null metadata becomes empty, sorting stays stable under the actual Java
comparator, and searchIndex already holds the exact lowercased terms.
The optional immutable snapshot packs concatenated UTF-16 code units, offsets
(row count + 1), exact group IDs and all-true flags once on the first native
query. The query and pure projection output are per invocation. Ordinary
legacy snapshots remain unchanged and never allocate or retain the native
corpus. The kernel uses
linear substring matching and exact group aggregation in source row order.
No Android view, live account, callbacks, mutable Java object or account key
crosses the boundary. Output is int32 pairs (snapshot row position,
zero for a song or positive count for the first matching row of a group).
Java validates the complete result shape before calling the ordinary downloaded
predicate, then reconstructs the existing Row identity and displayed metadata.
Download readiness remains Java-owned and is called exactly once for each
legacy-matching ungrouped row, including rejected download rows. For group
aggregation it is not called. Inputs over 100,000 rows, 4,194,304 text code units
or 16,384 query code units reject to the existing legacy implementation.

The Java facade exposes an explicit per-invocation boolean for Android's
default-off QA build flag; the host harness also has the explicit test-only
VM property `yumigram.rust.music_projection.qa=true`. Missing/false/unknown
host values keep legacy. The synchronous fallback stays legacy. A missing symbol (old prebuilt), missing bridge capability, normal
native rejection or invalid result shape selects legacy before live predicate
reads; fatal OOM/abort is not recovered. The account/lifecycle/query retirement
remains with the Java owner. Full Android packaging, instrumentation, actual
device parity, and bridge-inclusive end-to-end speed have not been verified.
The optional packed corpus is private to one immutable Java snapshot and is
lazily prepared only on the candidate path. There is no process-wide cache,
persistent native handle, owner key or downloaded state in it; an immutable
snapshot from another owner cannot reuse it. Unknown/mismatched categories
pack locally rather than mutating cached category identity. Arbitrary caller
lists are never cached. Native input arrays remain read-only, and small-result
materialization uses indexed access for random-access lists. JNI still crosses
the whole corpus per query, so QA opt-in is not permission to default-enable.
Device lifecycle and bridge-inclusive paired A/B traces must justify rollout.

## Separate account index prototype

The search-index crate had a Rust edition 2024 baseline compile failure at the
LRU tie-break pattern and a stale-owner defect: deactivation discarded the
active generation, so a delayed nonzero activation could rebind an old owner.
The candidate preserves generation highwater during deactivation and rejects
older/equal retired incarnations. Same-generation live activation is still
idempotent; old slot work cannot add/remove/query new-owner rows. Legacy
generation 0 cannot reactivate an explicitly deactivated slot. LRU clock wrap
and equal-age eviction remain deterministic.

A caller-normalized UTF-16 insert/search API avoids implicit re-folding of an
app-provided query or text; this is not proof of real Telegram search ordering,
highlighting or normalization. SearchHit still exposes the prototype's
synthetic stable-ID order and text. Search index remains standalone and must
not replace any Telegram live search path until that path's complete Java
oracle and owner lifecycle are established.

## Reproducible host gates

- Pinned Rust 1.99.1:
  `cargo test --locked --offline --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml music_index`
  (5 tests passed), and
  `cargo test --locked --offline --manifest-path TMessagesProj/jni/yumi-search-index/Cargo.toml`
  (8 tests passed; exact prior candidate failed Rust edition 2024 compilation).
- `cargo build --locked --offline --target aarch64-linux-android --lib --manifest-path ...`
  passed for both pure crates; rlibs are not an APK/native ABI link.
- Compile actual MusicLibraryFilter.java and the existing
  Tools/player-tests/MusicLibraryFilterTest.java with Java 17+;
  19 checks passed unchanged.
- Compile Tools/player-tests/MusicLibraryRustParityTest.java alongside the
  actual Java facade. With no library argument, 13 fallback assertions pass.
  Supply the absolute host JNI fixture library filename for linked differential
  parity on null metadata, duplicate row objects, Unicode/locale/UTF16,
  exact grouping, ordering, readiness reads, and bounded fallback. The test
  demands a non-null candidate, not an accidental pass through legacy.

Linked Linux host fixture using the exact Rust bridge and JNI implementation
returned **75,599 assertions passed (2,789 scenarios; 33,487 ordered rows)**.
The separately linked JNI fixture with omitted v1 native library/capability
returned **18 default/unavailable/old-prebuilt fallback assertions passed**.
These are actual host JNI calls, not simulated kernel outputs or device tests.

Three fresh-JVM diagnostic host-only timing runs from
`Tools/player-tests/MusicRustHostTiming.java` each used 30 warmups, 111
measured iterations per backend/size, randomized backend order with a fixed seed,
same generated ARTISTS corpus, and three mixed queries. Compared legacy Java,
uncached JNI Rust (ordinary snapshot), and cached JNI Rust (optional immutable
snapshot) in the same run. Ranges below are the minima and maxima of the three
run-level medians/p95s, not statistical confidence intervals.

| Tracks | Java median ms | Uncached JNI median ms | Cached JNI median ms |
| ---: | ---: | ---: | ---: |
| 1,000 | 0.068–0.122 | 0.147–0.213 | 0.034–0.049 |
| 10,000 | 0.099–0.127 | 0.649–0.734 | 0.242–0.258 |
| 50,000 | 0.702–0.913 | 4.553–5.199 | 1.323–1.374 |

| Tracks | Java p95 ms | Uncached JNI p95 ms | Cached JNI p95 ms |
| ---: | ---: | ---: | ---: |
| 1,000 | 0.357–0.398 | 0.355–0.423 | 0.090–0.098 |
| 10,000 | 0.446–0.463 | 1.049–1.300 | 0.335–0.414 |
| 50,000 | 4.237–5.098 | 6.843–8.525 | 1.742–2.131 |

The cached Rust route is consistently faster than the **uncached** Rust route
on this host; Java median remains faster for 10k and 50k tracks. The candidate
can retain at most 4,194,304 UTF-16 units plus bounded arrays/group lookup for
its current snapshot; none is allocated or retained by ordinary legacy paths.
The warm timing excludes first-use corpus packing, which is another reason not
to default-enable. It includes the JNI call and result materialization but
does not measure device frame time, Android startup/media/battery behavior,
or a real owner's UI. This is directional evidence for retaining the gated
candidate, not formal Android A/B proof or a claim of user-perceptible speed.
