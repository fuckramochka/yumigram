# R7 caption PCM: bounded optional JNI exact-equivalence receipt

Baseline: `27cb87d76640cc5b938802f3e0510e910924c01a` (R6). The actual owner is
`StoryCaptions.AudioDecoder.read`: decoded PCM16 is box-averaged into the
existing 16 kHz monophonic float feed for local caption recognition. This
change affects only the arithmetic over one borrowed direct codec buffer.
No change to ASR, model, audio extraction, codec lifecycle, persistence,
network, privacy/policy, recognition result or caption presentation.

The legacy loop remains byte-equivalent (indentation excepted); the parity
runner reconstructs the entire exact baseline owner after removing only the
new import, per-decoder helper and conditional. Codec, read/drain, pending
and position ownership remain Java. The Rust calculation preserves Java's
signed sum, f32 division order and repeated f64 phase arithmetic. For
integral phase and integral rate/16000, all additions at bounded frame
counts are exactly representable integers, so the integer indexing path
is equivalent. Otherwise the original repeated floating-point additions
are used.

Only `YUMI_CORE_QA_EXPERIMENT` constructs/uses the helper. It requires at
least 512 frames, 8–384 kHz, 1–8 channels, direct ShortBuffer at position
zero, <=262144 input shorts, <=65536 output floats, finite bounded phase,
sufficient array regions, and matching optional ABI. Tiny, unsupported,
unavailable, absent, rejected, or explicitly ambiguous spill allocations
stay on legacy Java. The native call owns only bounded transient scratch
(2048 stack floats or <=256 KiB heap) and copies logical output + pending
ranges only after validated result/phase; no pinned arrays, native handle,
or retained buffer. Java retains ownership of pending growth and catches
the optional allocation failure before native invocation.

## Exact parity

`Tools/rust-migration/check_caption_pcm_r7.sh` compiles actual C JNI
(with app-style fast-math), actual Rust, actual Java helper and two
exactly extracted legacy/candidate owner regions. Rust pinned 1.99.1,
host JVM 21 with Java17 source target. `-Xcheck:jni` enabled for fixtures.

- Native full corpus: 10,795 cases, 7,972 native blocks, 27,678,902
  bit-exact float samples, 1000 sequential read sequences, 64,781 checks.
  Compares output/pending contents, sentinels, precise f64 phase and
  read boundaries; covers direct buffers, both byte orders, rates,
  channel counts, integer and fractional phases, spill and small input.
- Six additional modes: each 1,795 cases, 9,051,702 float samples, 1000
  sequential reads; exact older ABI-v1 aggregate missing symbol, no
  Rust symbol, wrong ABI, compatible rejecting/corrupt-result mock,
  absent JNI, ordinary/default-off selection. Direct invalid lengths,
  aliases, wrong alignment, out-of-range phase and scratch reject tested.
- Rust direct unit tests 2/2, including exact phase/sample bits and
  invalid bounds/budget.

## Host paired owner arithmetic benchmark

Timing includes the actual Java helper/JNI/C scratch copy, with reusable
outputs and pending arrays, synthetic PCM buffers. Median/p95 in µs,
same process paired:

| Frames/rate/channels | Java p50/p95 | Rust path p50/p95 |
|---|---:|---:|
| 512/48000/2 | 2.245/3.967 | 1.013/2.905 |
| 1024/48000/2 | 8.406/8.726 | 2.976/3.226 |
| 1024/44100/1 | 8.166/8.496 | 4.027/4.168 |
| 1024/16000/1 integral phase | 10.630/11.021 | 0.811/0.951 |
| 1024/16000/1 fractional phase | 5.982/11.281 | 5.240/9.518 |
| 4096/48000/2 | 18.164/18.254 | 5.380/5.470 |
| 4096/44100/1 | 17.383/17.473 | 8.777/8.877 |
| 4096/48000/6 opposite byte order, spill | 30.768/39.915 | 7.444/7.774 |
| 4096/16000/1 integral phase | 22.773/31.969 | 1.222/1.453 |
| 16384/48000/2 | 77.625/215.722 | 22.592/83.005 |

Host median improvement in all measured >=512-frame workloads; 128
frames falls back. Measured Java allocations 0→0 bytes for reused arrays
(not a RAM reduction claim; native scratch is extra memory). The synthetic
host benchmark excludes actual decoder, ASR, UI and battery. No whole-app
speedup or Android device performance claim.

## Android qualification

`CaptionPcmRustInstrumentedTest` compiled against API36 android.jar,
JUnit and AndroidX monitor; it tests the real packaged optional JNI and
synthetic PCM helper, not MediaCodec or ASR, and requires
`-e yumiRustCaptionPcm present|absent`. Not executed on a real Android
device. Actual device captions, codec buffers, UI behavior, performance
and ASR quality remain to be tested.

Pinned NDK r27c (27.2.12479018) independent scoped matrix: all 16 ELF
links (arm64, armv7, x86, x86_64 × present/absent/mismatch/reject)
succeeded under full C LTO, production Rust fat-LTO archive prelink,
strict no-undefined and real exports map. 52 LOAD segments checked for
>=16 KiB alignment and offset congruence. Optional symbols remained
hidden/weak-undefined as intended; both actual JNI exports present.
This is the scoped shared object, not a whole-app production APK.

Candidate file SHA256 receipts:
```
35a70655b117527370da4e707f9aa7e5593ba0f446e68f606e563159bbb59882  caption_pcm.rs
8d055592bbd6be23115b79c073c86cb578b1c1811005bd31aab63f6fc09618ba  caption_pcm_jni.c
bf8351be90c19640a35637b4115ce7dbdd8937e635242660b17b085f7c0c0b0d  caption_pcm_bridge.h
81dbb37b7fccfa02da42c17692cfba14ef2bc41c83dd55038ef6b5a677e354e3  StoryCaptions.java
7812d058996000e296f11c6d362f1926a0ebc5e29ae1a7fcdf1d72126465ef71  CaptionPcmNative.java
945cfad10afd45328f143854189ea8e95deda19e45e6e2df11c2b7455a7dee74  CaptionPcmRustTest.java
```
