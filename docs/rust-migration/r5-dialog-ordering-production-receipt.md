# R5 — large dialog ordering, primitive snapshot and stable permutation

**QA-only owner/ABI candidate qualified on exact source host fixtures and
isolated Android ELF links. Ordinary application sorting remains unchanged.**
No full APK, device scroll/jank, battery, or native-inclusive RAM claim.

## Actual source and boundaries

At baseline `f04ace45b68add2621f5ff475fdb7a090ba56f4c`,
`MessagesController.java` contains `dialogComparator` and
`dialogDateComparator`. Sorting actual main and filtered dialog lists
repeatedly calls `MediaDataController.getDraft(dialog.id, 0)` and
`DialogObject.getLastMessageOrDraftDate`. Filter comparator also looks
up per-filter pinned rank every comparison. The stable Java ordering is:
folder first; pinned before unpinned; ordinary pinned order descending
rank; filtered pinned order ascending rank with MIN_VALUE meaning not
pinned; unpinned order descending max(last-message date, existing draft
date); equal comparator keys retain current input order.

New private `sortDialogsOnOwner` in same MessagesController routes five
existing Collections.sort sites (one public sortDialogsList, two ordinary
allDialogs and two filter allDialogs) to optional candidate and otherwise
the exact same comparator. Both original comparator bodies and all
filtering, unread/collapsed community, encrypted chat owner, forward
eligibility, draft, database, account and UI side effects stay Java-owned.
CommunityPeerDialog wrapper comparator is untouched. Source comparison
mechanically verifies the unchanged exact comparator block. Candidate only
considers exact ArrayList class, main Looper owning thread, QA compile-time
flag, 1024–20,000 rows and sampled adjacent keys with both >=4 ascending
and >=4 descending comparisons. Already/nearly ordered and reversed
lists stay TimSort source rather than adding snapshot/JNI overhead. This
heuristic is experimental performance selection and does not affect
ordering semantics.

- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java`:
  same sort points, new private owner helper, original comparator fields
  retained.
- `.../messenger/DialogSortRustBridge.java`: invocation-only snapshot of
  primitive [tier, signed order value] from the exact Java policies and
  draft/date getter, original Java object references retained in Java.
  No dialog IDs, titles, draft text, filter state, account information,
  messages or TLRPC objects sent through JNI. On return validate entire
  permutation, uniqueness, bounds, comparator order and stable index ties.
  Recheck original list references and every live key plus filter owner
  before publication. Any observable stale owner/key/list, malformed
  response, unsupported owner or native LinkageError falls back to the
  original Java comparator. Source list object is retained; verified
  permutation applied using set, then equal-comparator stable sort to
  preserve ArrayList.sort iterator/modCount invalidation semantics.
  No native callback or persistent data cache. This does not establish
  atomic behavior for unsupported concurrent background mutation of an
  unsynchronized ArrayList; main owner restriction + revalidation and
  QA-only gate deliberately avoid claiming that.
- `TMessagesProj/jni/yumi-core/src/dialog_sort.rs`: bounded in-place
  primitive index sort, explicit original index tie-break makes
  unstable Rust algorithm source-stable without extra Rust workspace.
  Signed 64-bit date comparison avoids subtraction overflow; pinned ranks
  restricted to i32. Caller owns output.
- `TMessagesProj/jni/rust-bundle/src/dialog_sort_bridge.rs`,
  `.../yumi-core/include/yumi_dialog_sort_bridge.h`,
  `.../yumi-core/bridge/yumi_dialog_sort_jni.c`: optional weak
  `yumi_core_dialog_sort_v1` capability; explicit ABI1 check, 2*n i64
  keys, n i32 caller output, count <=20k. Missing native, ABI mismatch,
  v1 old archive without capability all fallback. No Rust allocator
  buffers retained across calls.
- `Tools/rust-migration/r5-dialog-sort/`: exact Java comparator/owner
  harness, synthetic TL and draft map fixtures, real Java/C JNI/Rust
  parity, primitive (non-boxed) Java stable merge-sort control and
  Android ELF crosslink test.

## Correctness and ELF qualification

```sh
R5_DIALOG_CASES=200 PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r5-dialog-sort/check_dialog_bridge.py
R5_DIALOG_CASES=200 R5_DIALOG_BENCHMARK=1 PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r5-dialog-sort/check_dialog_bridge.py
bash Tools/rust-migration/r5-dialog-sort/check_android_dialog_link.sh
```

Unit tests 2/2. Exact original comparator block SHA256
`3f8439f45211789bd040e04b5c09dad6d35838f67dd1d8d5f3117f22b26130b8`.
Exact source baseline/current comparator block and actual owner helper
compiled scoped API36 with source/target17 on JDK21. Exact
`DialogObject.getLastMessageOrDraftDate`, `MediaDataController.getDraft`
body (host instrumentation increments read counter), repository
LongSparseIntArray/ArrayUtils. Synthetic generated TL fields, Looper and
primitive sorted-array draft lookup approximate the AndroidX structure;
not the full Android class graph or real AndroidX timing.

| Mode | Actual owner/primitive identity cases | Assertions |
|---|---:|---:|
| QA true, present ABI1 | 322 | 901,611 |
| QA true, absent ABI | 322 | 901,286 |
| QA true, wrong ABI | 322 | 901,286 |
| QA true, ABI1 old no-capability | 322 | 901,286 |
| QA false, present ABI | 322 | 901,610 |

Both boxed-control initial run and final primitive control repeat passed.
Full original vs actual Java owner vs Java control order comparisons by
object reference, plus native raw permutation vs exact stable order.
Includes 0,1,2,10,255,1023,1024,1025,2k,4k,10k,20k rows; random,
sorted, reversed, near sorted, high tie workloads; both filter/ordinary;
folder priority, negative/sentinel pins, extreme signed dates/drafts,
duplicate object identities, stable equal keys; malformed permutation,
bad row shapes/tiers/pin bounds, stale key/list/owner rejection, iterator
invalidation, off-main legacy path. All synthetic; no account data.

NDK r27c 27.2.12479018, Rust1.99.1 panic=abort, API24: 16 isolated actual
C JNI + Rust links across ARM64/ARMv7/x86/x86_64 x four capability modes,
52 LOAD segments >=16KiB alignment and congruence. Production exports.map
actual, JNI entry exported, Rust ABI local when present, weak undefined
for old/missing capability. No full aggregate, APK or Android runtime by
this evidence alone.

## Full owner synthetic host performance

Final benchmark uses primitive stable Java merge-sort control (no boxing).
11 round-robin samples, 4 warmups per mode, same fixture cloned list per
call, full original/actual owner calls including snapshot, native
marshalling, revalidation and publication. JDK21 and Rust1.99.1 -O.
Shared host concurrent work adds timing variance. Draft map fixture
contains synthetic primitive sorted arrays and the actual getDraft body,
not a physical Android database or real AndroidX implementation. Draft
read counts are exact for these fixtures.

| Fixture | Legacy median / p95 µs | Rust JNI owner median / p95 µs | Primitive Java key-sort median / p95 µs |
|---|---:|---:|---:|
| Random 1,024 | 801.77 / 1046.61 | 108.42 / 221.93 | 180.14 / 204.41 |
| Random 5k | 6831.27 / 7995.75 | 1043.66 / 1476.20 | 1547.02 / 1982.25 |
| Random 10k | 16825.33 / 23867.48 | 2341.56 / 6826.61 | 3070.20 / 3469.65 |
| Filter random 10k | 34278.00 / 36555.44 | 3321.79 / 4278.21 | 4343.87 / 5767.77 |
| Already sorted 10k | 1390.90 / 1935.14 | 1476.08 / 2481.85 | 1428.56 / 1595.63 |
| Near sorted 10k | 2517.73 / 4240.12 | 2538.29 / 2942.16 | 2363.96 / 2774.41 |
| Reversed 10k | 1615.50 / 1838.59 | 1591.28 / 2903.11 | 1608.40 / 2072.37 |
| High ties 10k | 12211.41 / 15797.98 | 2822.27 / 3118.56 | 3050.74 / 3843.07 |

Rust random 10k median about 86% lower than original synthetic owner,
about 24% lower than primitive Java key-sort; filter random about 90%
lower than original. Main benefit is fewer draft/pin lookups with
snapshot. For ordered input selector keeps legacy, with small sample
overhead. Initial separate benchmark with boxed Java control yielded
similar legacy vs native direction. Rust p95 variance at 10k random
is worse than Java control in final run; no universal native claim.

| Fixture | Draft reads/call legacy → QA | Java allocated bytes legacy → Rust / primitive Java |
|---|---:|---:|
| Random 1,024 | 16,442 → 2,045 | 7,402 → 31,114 / 35,226 |
| Random 5k | 101,256 → 9,535 | 45,757 → 146,533 / 166,549 |
| Random 10k | 220,504 → 18,943 | 92,164 → 291,540 / 331,556 |
| Filter random 10k | 216,270 → 18,612 | 92,164 → 291,540 / 331,556 |
| Already sorted 10k | 18,818 → 18,936 | 41,358 → 41,454 / 41,454 |
| Near sorted 10k | 33,850 → 33,968 | 72,142 → 72,238 / 72,238 |
| Reversed 10k | 21,300 → 21,420 | 92,158 → 92,254 / 92,254 |
| High ties 10k | 164,106 → 18,942 | 92,164 → 291,540 / 331,556 |

Java allocated bytes are per JDK thread, native heap excluded. Snapshot
adds Java allocation on selected cases (about 200 KiB per 10k list), and
C temporary output and possible JNI input copies add transient native
bytes. **No RAM improvement claimed.** Native Rust sort itself uses the
caller output and no retained data/workspace; device memory and frame
latency determine whether optional route is justified. Do not default
enable based on host synthetic map speed, and do not apply if sorting
mainly incrementally already ordered.

## Shared integration (root only)

1. add `pub mod dialog_sort;` in `TMessagesProj/jni/yumi-core/src/lib.rs`;
2. add `mod dialog_sort_bridge;` in rust-bundle src/lib.rs;
3. add `yumi-core/bridge/yumi_dialog_sort_jni.c` in tmessages CMake;
4. add `dialog_sort_v1` to expected **new** archive export list in
   prebuild/build_rust_bundle.sh; existing wildcard retains it;
5. existing messenger.* native R8 rule and Java_* export map cover
   DialogSortRustBridge.projectNative(long[],boolean)->int[].
   Keep ABI version1 and optional capability fallback. Physical Android
   DEX/native packaging and real device route/parity remain separate.
