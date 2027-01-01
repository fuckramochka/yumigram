# R10: voice overlay trim/rebuild word index and stable particle sort

The VoiceFieldOverlay trim/rebuild animation uses a maximum of 400 text
tokens. For each qualifying sampled pixel (~1,300 selected particles), the old
cut/return logic scans all words, with the returned-word branch repeatedly
calling Android layout.getLineForOffset plus line top/bottom. Its selection is
the eligible word overlapping the y coordinate whose x position is greatest
while still satisfying x >= position - dp(2); first source identity wins a
numeric tie.

Capture actual owner word positions/bounds once per morph. A local index
stably orders only eligible words by descending numeric x, builds a reusable
row-local eligible order when y changes, and binary-searches the first
threshold satisfied by each sampled x. The original inclusive vertical bounds,
first-source tie, -0/+0 equality and NaN-comparison behavior are retained;
NaN x position cannot match. The returned branch requests each added word's
layout line once rather than repeatedly per sample. No change to text,
tokenization, word position/size, layout, visible clipping, delays, particle
count cap, random stream, sampling/hash, motion or rendering. Source proof
checks all original random calls and original particle payload/spawn lines
remain unchanged in the affected methods. New owner stores only numeric
geometry, not text.

The two arrival-order paths also previously boxed Integer indices and sorted
them with Float.compare. A composite primitive key combines the exact
Float.compare signed ordering (including -0/+0 and canonical NaN sort key)
with original source index to preserve stable ties. Raw float payloads,
including NaN bits, and the unused array tail are copied unchanged. Direct
Java primitive sort is default. Optional Rust uses the same unique keys,
bounded copies and native try_reserve_exact (allocation refusal falls back
without mutating input), and is used only in QA builds for counts 512..4096.
JNI touches only local numeric triples, not user text/audio, and publishes
only on successful native return. Missing or incompatible native entry
falls back to direct Java.

## Proof

`Tools/rust-migration/r10-voice-word-index/run.sh` extracts immutable
f04ace45 original wordAt and returned-word selection/old sort snippets, and
actual current index-owner method from VoiceFieldOverlay. Synthetic layout
(no physical Android/text content) records each line lookup. It compiles
the current pure Java classes and actual production Rust/FFI/C JNI.

- 3,062,880 exact lookup and old/direct/native/QA stable raw-bit sort
  comparisons; randomized positions/bounds/special floats, 0..400 words,
  0..1340 triples, ties, arbitrary float payloads and preserved array tails.
- 160,000 exact extracted owner cut/add word identities plus one layout
  line lookup per added word; baseline loop still uses old repeated lookup.
- 64,134 sort fallback floats **each** missing JNI, ABI-v1 missing optional
  symbol, incompatible ABI; 46,254 default-off/tiny/unsupported floats against
  compatible aborting-native trap. Two pure/FFI Rust tests.
- Real Android NDK r27c/API21 isolated production-helper cross-links for
  four ABIs, all 16 LOAD segments align to 16 KiB, expected JNI symbol.

## Paired host timing

Three fresh OpenJDK 21 JVMs, 301 paired samples, fixed-seed backend order.
Lookup includes construction of the model with 1,300 synthetic sampled
coordinates and its row-local candidate filtering. Baseline uses existing
precomputed field bounds, so does **not** count the added-word Android
layout lookup overhead that the owner change avoids. Latest 400-word
per-run median range: original 0.668–1.012 ms, index 0.135–0.145 ms.
The index allocates about 9.7 KiB once for the 400-word fixture versus no
extra old lookup allocation. Source and exact parity are more important
than the synthetic ratio for cold/short text.

1340-triple latest measured median: old boxed sort 0.235–0.303 ms,
direct Java 0.069–0.074 ms, actual Rust+JNI 0.020–0.029 ms. Java thread
allocation old 46,840 bytes, direct 26,832 bytes, native zero Java bytes.
Native still makes bounded temporary C/Rust input, copied triples and key
allocations and immediately frees them. No physical device render, total
animation frame-time, text-layout timing or audio speed claim. QA native
remains off by default.

## Shared integration

- `pub mod voice_triplet_sort;` in yumi-core/src/lib.rs
- `mod yumi_voice_sort_bridge;` in rust-bundle/src/lib.rs
- `yumi-core/bridge/voice_triplet_sort_jni.c` beside other bridge C files
- `voice_triplet_sort_v1` required export for newly built complete bundles.

Export `yumi_core_voice_triplet_sort_v1` and JNI entry
`Java_org_telegram_ui_VoiceLive_VoiceDustTripletSort_nativeSort` match
existing linker/prelink wildcards. Existing ABI check and weak new symbol
leave old prebuilt fallback supported.
