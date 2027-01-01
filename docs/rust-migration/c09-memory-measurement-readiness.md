# C09 — memory measurement readiness

**Verdict: NOT MEASURED / NOT SATISFIED.** `adb devices -l` currently lists no device. There are no APK-bound PSS, heap, RSS, GC, battery, stall, or playback receipts. This report records prerequisites and capture gaps only.

## Backlog contract

C09 depends on C05 and G08 and must produce evidence for B07/B08/B09 plus the Masterplan's B12 (60-minute mixed-flow soak) and B13 (24-hour idle/notification trial). Backlog acceptance explicitly requires playback stalls, PSS, battery/notifications, and a physical device. The existing `media-memory-profile.md` proposes 5-minute idle, 10-minute voice, 10-minute round-video, 5-minute handoffs, repeated five times in alternating baseline/candidate order, with screen-on/off labeled separately. `media-soak-gate.md` separately specifies a 45-minute G08 session. Keep the C09 and G08 receipts distinct; one does not silently satisfy the other's duration or scope.

## Missing evidence

| Area | Required raw receipt | Current state |
|---|---|---|
| Artifact/device identity | Exact APK SHA-256, package/version/signer, ABI/build ID; physical ARM64 model/API/fingerprint/page size/refresh rate; source commit/tree | No APK or attached device receipt |
| Memory and GC | Timestamped samples at 30-second cadence with PSS, Java heap, native heap, RSS, GC count/time; CSV or raw dumps and summarization method | No samples or trace |
| Playback reliability | Timestamped voice, round-video and music start/stop/handoff events; stalls/rebuffering, dropped frames, errors, owner generation; exact fixture hash and cached/uncached state | No device playback events; existing G01/G05 checks are source/synthetic only |
| Power/idle/background | Start/end battery and thermal state, controlled screen state, battery delta, wakeups/notification delivery and delay | No physical-device trial; B13 24-hour run absent |
| Long soak | B12 60-minute mixed-flow sequence including restart/rotation and process memory; crash/ANR/native logs | No soak; G08's separate 45-minute run also NOT RUN |
| Trace provenance | Perfetto/system trace for a complete run per scenario, exact commands, exit codes, raw log paths and deviations | None captured |
| Comparative result | Matched baseline/candidate APKs and same device, fixtures, cache/network/thermal conditions, alternating run order, variance/noise | No candidate run and no baseline measurements |

G02's WAV/PPM fixtures are deterministic but the PPM files are frames rather than an app-ingestible video/container. G08 already calls out that playable synthetic media must be prepared and hashed before device work. Do not claim these fixtures exercise app decoding or calling.

## Available host tools (checked 2027-01-01)

- Present: `/usr/bin/adb`, `/usr/bin/perf`, `/usr/bin/sha256sum`, `/usr/bin/date`.
- Not found on PATH: `simpleperf`, `perfetto`, `java`, `gradle`.
- `adb devices -l`: empty device list. Host `perf` does not provide Android process PSS, Android GC, codec stalls, or battery evidence. Device-side `dumpsys` and Perfetto commands cannot be exercised here.
- `media-stability-tests/README.md` documents three JDK 17+ source-extraction harnesses. They are not device/decoder/energy tests; Java is unavailable in the current host environment.

## Ready-to-capture sequence

1. Obtain a supported physical ARM64 device, exact approved APK and signer/build identity, plus hashed app-ingestible synthetic voice, round-video and music fixtures. Use a disposable synthetic account.
2. Freeze device state and record API/build, ABI/page size/refresh rate, battery/thermal state, network, cache state and source/APK identity. Run source harnesses in a JDK 17+ environment and save full command/output receipts.
3. Capture the C09 scenarios and five alternating baseline/candidate repetitions described in `media-memory-profile.md`; sample process memory every 30 seconds and capture a complete system trace per scenario. Capture playback events/counters alongside memory samples.
4. Separately execute B12's 60-minute mixed-flow restart/rotation trial and B13's controlled 24-hour idle/notification trial. Keep distinct receipts and label every missing field `NOT RUN`.
5. Summarize raw data only after runs: peak/steady PSS, Java/native heap, RSS, GC count/time, stalls/drops, battery change, wakeups/notification delivery, variance, and invalidations. Attach the exact raw artifact paths and APK/device identities.

**Closure rule:** C09 remains open until the physical-device scenarios, B12 and B13 have reviewable raw receipts tied to exact APKs and the comparison conditions are controlled. A plan, host harness, or G08 receipt alone is insufficient.
