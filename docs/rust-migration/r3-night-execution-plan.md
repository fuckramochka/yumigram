# R3 — new next-wave execution plan: measured speed without loss

Snapshot reviewed: optimization remote R1 parent
`95edd4fe34b30ccc1e70583fba4dc9f607b48f76`, local R1
`f04ace45b68add2621f5ff475fdb7a090ba56f4c`. R2 works in parallel; R3
does not assume any in-progress R2 result is accepted. Original
`YUMIGRAM_RUST_BACKLOG.tsv` at R1 has 100 entries: 7 REVIEW, 3 IN_PROGRESS,
2 BLOCKED and 88 NOT_STARTED; some NOT_STARTED entries have useful
documentation, which is not executable/device evidence. There are zero
app-integrated accepted device milestones inferred from those labels.
Keep existing masterplan/backlog references; this is an execution-focused
next wave, not a replacement of all original gates.

## Ordered independent lanes

| ID | Scope & source owner | Immediate deliverable / step | Acceptance and dependency |
|---|---|---|---|
| R3-01 P0 | R2 source qualification — existing core/music/LRC/waveform owners | finish exact JNI present/missing/mismatch, race/oracle/ABI checks; exact path staging | independent pass; aggregate provenance, no policy/renderer changes. No broad git add on selective checkout. |
| R3-02 P0 | native build + APK owner — rust-bundle, CMake, prebuild and CI | finish pinned submodule/lock closure, complete tgrust native links, CI normal and opt-in variants, signed install-over APK | exact SHA/tree/artifact signer and ABI ELF alignment; fallback/old flags verified; no 16KB or install claim until measured |
| R3-03 P0 | app acceptance owner with same-device access | build synthetic benchmark scenario runner; install-over same-signature baseline/candidate on A71; collect short/warm/startup/chat/music/voice traces first | no mutation of actual accounts; old settings/plugins retain values; compare physical UI and jank, allocation, PSS, CPU, battery and crash; no claimed success from host tests |
| R3-04 P1 | text scan — `Emoji.java::parseEmojis`, `EmojiData.java` | isolated Rust + exact UTF-16 Java oracle + host actual JNI/full decode (implemented, see r3-emoji-candidate.md); first consider Java plain-text control | 158,257 pure exact and 150,252 host JNI exact cases; short native slower, long-mixed native faster on host; no prod linkage. Android owner trace + same-device end-to-end gate first |
| R3-05 P1 | account-safe local search — `yumi-search-index`, exact chosen source caller, F06/F08 | select **one** existing high-cost caller from trace; freeze exact Java normalization/transliteration, ordered hits/highlights/aliases and owner generation; map synthetic multi-account dataset and executable oracle | no app integration based on prototype lowercase/ID-sort; all matched source IDs and UTF-16 highlights exact, stale logout/rebind rejected, bounded bytes as well as rows, no user data copied |
| R3-06 P1 | list projection — `DialogsSearchAdapter`, F01–F05 | measure actual snapshot/diff/sort allocation; build fixture of 100/1k/10k stable rows, owner snapshot/replay; move expensive computation off main only if parity safe | Java worker control first; one complete batch native only if measured benefit. Keep RecyclerView, View lifecycle, accessibility and ordering |
| R3-07 P1 | profile / orbit — existing `ProfileGiftOrbit` geometry helpers | exact input/output replay of geometry and hit ordering, record Android synthetic motion traces at 60/90/120Hz | Java draw, spring/gesture owners unchanged until trace selects material pure hot loop; no per-frame JNI if bridge dominates; no arbitrary redesign |
| R3-08 P1 | media ownership, `FileStreamLoadOperation` / `VideoPlayer` / `MediaController` | existing T26 wakeup/race guards and range decisions, 30–60min voice/round synthetic soak; stale retry/source replacement/error stress | keep decoder, network, surface, JNI lifetime, cancellation and Java owner; no codec rewrite. Detect actual underrun, stall, crash, PSS |
| R3-09 P2 | bounded cache projection — `CacheByChatsController`/Cache UI; read-only fixture | profile scan/group/sort costs; freeze exact path and synthetic file metadata oracle | no native filesystem deletion, no app account leak, no native permanent duplicate cache; offload only pure aggregation if proven |
| R3-10 P2 | update delta — `YumiDeltaPatch.java` and Tools/yumpatch.py, H06/H07 | run same generated gold vectors against Java/Python and candidate Rust bounded parser; stage only byte reconstruction into owner-controlled fixture | SHA base/output exact + malformed/cancel/underfill/truncation; Java retains same package/signature/install policy; reject if I/O dominantly limits latency |
| R3-11 P2 | settings/plugin facade H01–H10, localization | exact DEX selector and theme/route/signature inventory plus synthetic plugin compatibility tests; preserve settings and own transparent privacy controls | no hidden bypass behavior, no new protected-API changes; same Android/Java descriptors and translations; unchanged features do not mean tested features |
| R3-12 P3 | integrated acceptance/release A08, J02–J10 | independent audit of one exact build + known rollback; publish honest changelog with measured scope and gaps | freeze new risky work before deadline; artifact SHA and APK signature verified, exact-version installed test if possible. Stop on data/correctness regression. |

## Selection / prioritization discipline

- Parallelize tasks with exclusive source owners. Use isolated worktrees or
  explicitly enumerated paths. Root integrator stages only approved file
  lists; do not accidentally stage intentionally missing selective-tree
  files. Each completed slice provides exact source identities, tests,
  failure evidence, timings, and untouched owners.
- Do not translate all Java/Kotlin/C++ mechanically. Java/Kotlin Android
  views, spans, rendering, lifecycle, accessibility, plugin/public ABI,
  themes/settings and account/session side effects remain authoritative.
  Keep established native networking/MTProto, cryptography, database
  schema, media codecs, and push behavior. A re-implementation must not
  change user-visible behavior, system permissions, signing or data.
- Profile before native selection: prove hot pure input → output kernel,
  extract oracle from actual source, include a better Java algorithm as
  control, batch across JNI, version and bound buffers, and preserve a
  tested fallback. A host-only candidate may be committed for further QA,
  but keep ordinary user mode unchanged and distinguish this from a release.
- For CPU/RAM claims use the exact existing C01 protocol and C10 score,
  same physical device and build type, same locale/network/cache/refresh
  rate/thermal controls. Report p50/p95/p99 and raw observation counts,
  allocations/GC/PSS; never present isolated kernel speedup as app speedup.
  Include short, common-case and adversarial inputs; skip candidate if
  completion time, bridge overhead or memory costs erase benefit.
- Night work: advance verified independent milestones, commit each
  coherent reviewed set and preserve checkpoint/provenance. Build signed
  artifact from a known exact stable candidate, not uncommitted files;
  do not push master/yumior. No forced rollout, no key or personal data in
  repository. Deadline cutoff means stop active implementation, retain
  the latest artifact if it actually exists and report what remains.

## New rollout ladder and hard stop

1. Source semantics + exact host oracle (R3-04 achieved).
2. Test-only native build + real host JNI complete-cost differential
   (R3-04 achieved for String and counter, not Android).
3. Four ABI build/package and actual Android entry-point smoke. Production
   fallback unavailable? HOLD rather than ship a broken selector.
4. Device acceptance with baseline/current candidate and ordinary users'
   output parity, including install-over/no data reset, language and
   existing plugin/API behavior. Separate profile gesture and media
   soak scenarios. Record receipt for exact APK/signer.
5. Measure full owner path, not merely pure compute. Choose native
   only where the measured device gain is worth complexity; e.g.,
   R3-04 host result favors long mixed strings only and Java control
   favors common plain short strings.
6. QA opt-in, rollback then explicit rollout. No deletion of legacy
   code until independent complete acceptance. On any mismatch,
   account-data risk, crash, regression or missing artifact proof:
   isolate and HOLD this slice; continue safe independent work.

R3-04 update: the root has requested an optional production-connected
candidate, prepared under the same QA-only flag and restricted to immutable
String, long low-density samples with strict fallback. The exact owner,
JNI and four Android architecture link receipts and integration instructions
are in `r3-emoji-production-receipt.md`; no physical or normal-build
activation claim.
