# R5/R6 — expansion and release plan

Status at R5 source cutoff (commit 20d59be): 17 exact Rust C ABI
definitions (six original plus eleven optional), 11 exact Java JNI methods
and three non-JNI owner probes. All 43 integrated pure Rust tests passed.
R2 and R3 have real full four-architecture aggregate receipts; R4 full
ARM64 and ARMv7 qualified with the remainder in progress. No physical
Android acceptance or stable default activation is implied.

## Completed source work

- R2: LRC compact wire, retained index/music worker, bounded/concurrent
  waveform. Actual source and host differential tests.
- R3: emoji long text, fused PCM conversion, artwork blur and conservative
  bitmap needInvert scan. Real Android ABI links and full aggregate.
- R4: Yumior contour cache/native batch, rich-text interval composition,
  photo enhancement histogram. Settings search uses measured better
  Java algorithm (native JNI was slower for the real 20-row registry).
- R5: round-video inward contour, SVG path parser, bitmap average sums,
  stable large unordered dialog sort. Round-video shape cold startup
  uses exact lazy Java holders instead of eagerly constructing four
  profiles. These are production-connected **QA selectors**, except
  proven ordinary Java corrections, not a total rewrite.

## Next wave lanes — source and complete-owner test first

| Lane | Actual domain | Next deliverable / hard gate |
|---|---|---|
| R6-01 | Round video + photo rendering | Real device frame traces, confirm cache and contour shape exact; keep GPU/Canvas and media codec owners. |
| R6-02 | UI text/transliteration | Exact LocaleController mutable-map and locale parity; compare Java key cache against batch JNI. Do not remove plugin-observable fields or change localization. |
| R6-03 | Music cold load | Exact ref-key parsing across accounts, duplicate order, Unicode and malformed keys; retain SQLite ownership; Java control may win. |
| R6-04 | Metadata / ID3 | Pure bounded byte compaction with exact unchanged tail/offset; synthetic compressed/error cases and actual owner. No file/security/codec changes. |
| R6-05 | Animation alpha channel | Existing optimized C versus bounded native SIMD or Java control. Reject native if bridge or memory cost dominates. |
| R6-06 | Chat list storage / search | Profile per-account immutable snapshot, exact stable sort/highlights/locale, preserve DB/session and generation. R5 large-sort QA is not a new search index. |
| R6-07 | Date/time and media grouping | Preserve locale timezone/daylight offsets and exact ordering, including invalid data; Java formatter owners remain. |
| R6-08 | File stream/ranges | Real trace wait, snapshot ownership and range mutation audit; prove EOF/byte equality and cancellation. No replacement of network/file IO to force Rust. |
| R6-09 | Repeated visual math | Exact rendering/animation parity, avoid per-item JNI, precompute invariants and clear cache ownership. Native only where complete measured frame work wins. |
| R6-10 | Media preview asset parsing | Separate syntax-only bounded native parsers, preserve XML/URL/file validation and Android drawing. Never relax existing security or format limits. |
| R6-11 | Native packaging | Full archive old API/type parity all ABIs, source-content and raw archive cache identity, signed QA artifact with same package/signature. |
| R6-12 | User acceptance | A71 same-build baseline and QA; install-over and rollback; synthetic chats/music/voice/video/SVG profile checks, app startup, jank, CPU, RAM and energy. |

## Release sequencing

1. Preserve each independent source commit and checked-in legacy prebuilt
   archives; never stage missing paths from a selective checkout.
2. Run the current marked QA build through the exact Docker NDK; it must
   prove the aggregate manifest, APK ELF build ID, all expected JNI
   methods and the same public signing-certificate fingerprint. An
   unmarked optimization push is not a build request.
3. Keep a successfully verified QA APK as a rollback candidate while new
   waves qualify. Start the final intended night artifact early enough for
   retry; mark only the chosen exact head, do not repeatedly cancel builds.
4. Before any ordinary default activation require actual phone smoke and
   same-device measurements. Distinguish host timings, cross-compiled
   archive, full APK signing, installation and real feature behavior.
5. Preserve package ID, signature, user databases, MTProto/crypto,
   permissions, settings, themes, plugins, and native Android views.
   A native selector must fall back atomically when missing or invalid.
6. Stop a migration if measured JNI work is slower than Java/control, if
   ownership cannot be proved, or if new code changes observable output.
   A rejected native experiment can remain an isolated documented test,
   not a dormant unqualified ordinary feature.
