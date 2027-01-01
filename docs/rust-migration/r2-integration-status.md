# R2 — integrated source and host qualification

The original optimization R1 source tree was published as commit
`01fe646d0eb0ecfa5f2e5676f80ab7a6d3df50db`.
R2 is three independently qualified, fast-forward commits:

- `e24c098aca2d5492ffdf29f4e149b6cef8057f38` — compact LRC2 lyric wire;
- `8012c494c209764bff42c1d621e570c8bf5cb677` — worker and Rust index lifetime;
- `3cd4c4edebdcf3bc031dbede33427eef1882e524` — streaming waveform and native decoder ownership.

The last exact tree is `3be9eedb835b9e6b6d6d4da515c963d4ced41873`.
No signing key, package identity, app data, settings schema or stable native
networking implementation was changed.

| Candidate | Actual evidence | Limits |
|---|---|---|
| LRC2 | 2,007,856 real Java/JNI/native parity assertions over independent R1/R2 code; four wire compatibility modes. Synthetic 100/1000-row wire −29.6%, Java allocation ~−44%, native-call median −33% to −38%. | Owner paths scoped compiled against Android SDK, not installed or physically tested. |
| Music worker/index | 76,281 actual JNI parity assertions, 43,627 worker, 338 backpressure, 90 dialog assertions. 10k-row group request 10,080→64 allocated Java bytes; 96 completed UI callbacks →1; retained JVM backlog heap 43.218→0.451 MB. | Host JVM memory probe, not total phone RAM; both selections remain explicit QA only. |
| Waveform | R1 deterministic concurrency failure reproduced 200/200 per mode; R2 0/200. Real pinned Ogg/Opus C decoder with JVM JNI 2,460 exact 63-byte comparisons across 4 modes; 992 allocation/ownership fault cases, >17M chunk state checks. | No Android decoder runtime or end-to-end battery/FPS proof. Legacy C ownership correction affects ordinary builds; new Rust kernel still QA-only. |
| Android native link | All 4 ABIs present/absent/incompatible in 12 true NDK isolated ELF links; 40 PT_LOAD aligned ≥16 KiB. Full aggregate and source-binding receipt separate. | Isolated actual ELF link, not a signed installed APK. |

Detailed evidence: [LRC2](d08-lrc-r2-receipt.md),
[music](music-rust-projection-v1.md), [waveform](d09-waveform-r2-receipt.md),
[native links](r2-android-native-link-receipt.md).

## Next release gate

Freeze exact source before rebuilding the pinned aggregate. Validate its
full legacy export names and symbol types, no unresolved strong optional
symbols, new manifest capabilities, APK build ID/signing and QA flag.
Normal APK builds retain Java/C fallback; explicit QA APK is a test
artifact, not stable rollout. Only same-device acceptance can establish
real app-wide performance, battery and feature parity. Continue independent
R3 candidate work under the separate execution plan, retaining source
oracles and localized owner fallback.
