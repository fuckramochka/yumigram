# R11: RTMP local avatar placeholder I420 conversion

Scope: one-shot local fallback image conversion, called by StallPlaceholder when an avatar
is constructed/refreshed, not stream decoding or continuous video frames. Exact source
baseline f04ace45b68add2621f5ff475fdb7a090ba56f4c. Preserve Bitmap.getPixels,
WebRTC JavaI420Buffer construction, direct Y/U/V slices, stride and release ownership.
Production caller only substitutes conversion dispatch. Integer coefficients, top-left
chroma selection, alpha treatment, byte wrapping, and absolute positions unchanged.

Default Java separates the Y pass from even-row/column U/V pass. QA-only optional
native v1 uses one bounded input copy plus existing direct plane output addresses.
JNI validates dimensions, lengths, strides, read-only state, limits, direct capacity,
and disjoint ranges before dispatch. FFI additionally guards pointer alignment/range
arithmetic, overlap, and bounds. No pointers, frames, photos, handles or caches retained.
Missing/mismatched capability or JNI symbol uses Java. Native false is only before
writes. Caller valid writable plane shape is an invariant of WebRTC allocation.

Host exact checks: 19,394,810 plane bytes including odd shape, stride padding,
RGB/extremes/seeded noise, sliced direct buffers; invalid readonly/overlap/heap/short limit
rejected and unmodified. 345,600 bytes each missing JNI, absent/mismatched ABI,
and disabled QA trap. Rust FFI guard test passed. 4 isolated Android ABI ELF links passed
with 16KiB-aligned LOAD segments. Not full APK or physical Android validation.

Representative host process paired 640x360, warm 400 rounds, 301 timed rounds:
old median .779–.855ms, Java split .699–.763ms, native .199–.259ms (full JNI input copy);
old p95 1.103–1.228ms, Java p95 1.000–1.286ms, native p95 .319–.747ms.
Fresh JVM first conversion (3 each): old 14.629–22.951ms, Java 10.249–13.751ms,
native 1.343–2.058ms. Bitmap and frame allocation excluded as common unchanged work;
cold measurement includes class initialization and JIT dispatch, not actual Android latency.
Practical improvement conditional on real-device profiling; do not assert a decoding,
RAM, battery, playback or FPS gain.

Integration: add avatar_i420 core module, yumi_avatar_i420_bridge bundle module, C bridge
avatar_i420_jni.c and required native symbol yumi_core_avatar_i420_v1 to existing QA
bundle export qualification; no ABI bump. Existing compatible bundle guard retained.
