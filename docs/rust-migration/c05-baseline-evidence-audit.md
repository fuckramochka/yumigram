# C05 — baseline evidence audit

**Disposition:** NOT SATISFIED. `mixed-flow-baseline.md` is a capture plan and template; it contains no measured C05 run. This audit adds no measurements.

## Acceptance target

Backlog C05 requires traces for B01–B05 and B07–B14, on the same device/environment, with PSS, GC, and jank evidence. B06 is assigned to C04's music baseline. The masterplan defines B12 as the 60-minute mixed-flow soak with restart and rotation, measuring peak/steady PSS and RSS, Java/native GC, crashes, and ANR. C05 therefore needs both the broad B01–B05/B07–B14 baseline coverage and an actual B12 soak receipt.

## Evidence present and missing

| Scope | In the existing plan | Required evidence still absent |
|---|---|---|
| B01–B05 | Routes and metric names are listed | Executed traces, raw samples, device/build identity, per-scenario result receipts |
| B07–B11 | Playback, media, background, account, and upgrade routes are listed | Fixture-backed executions and traces; B09 needs an opt-in controlled device; B11 needs sandbox builds |
| B12 | 60-minute sequence and memory/stability fields are described | Timed action schedule, physical run, PSS/RSS time series and peaks, Java/native GC samples, jank/frame pacing, restart/rotation receipts, crash/ANR outcome |
| B13–B14 | Idle/notification and plugin routes are listed | Controlled 24-hour run and synthetic plugin callback/ABI evidence |
| Cross-run comparability | C01 metadata and AB/BA rules are referenced | Frozen baseline APK SHA/build profile, same physical device and environment, observed refresh/thermal state, fixture/seed, tool versions, valid/invalid sample counts |
| Results | A run template exists | Raw sample files and hashes, trace files and hashes, metric units, summary/variance, and explicit missing instrumentation fields |

No physical-device trace, raw sample set, APK digest for a run, PSS/GC/jank result, or B12 receipt is recorded in the reviewed C05 plan. `adb` is installed, but `adb devices -l` returned no attached devices in this checkout; this confirms no currently attached device, not that no test device exists elsewhere.

## Preconditions to collect the evidence

1. Provide an authorized physical test device and record model/RAM, Android/API, ABI/flavor, observed refresh rate, build identity, power/thermal conditions, and tool versions.
2. Produce or identify a release-like benchmark APK and record its SHA-256 and commit/tree. Keep baseline and later candidate on the same device and comparable environment per C01.
3. Prepare deterministic synthetic fixtures and record their IDs, seeds, sizes, and controlled network profile. Use a synthetic test account and local/authorized media; preserve privacy constraints in the plan.
4. For every B01–B05 and B07–B14 scenario, freeze exact actions/timing and fixture route; capture Perfetto/frame pacing plus applicable memory, GC, latency, stall, battery, or callback data. Do not substitute average FPS for frame deadline/jank evidence.
5. Run B12 for 60 minutes with the same timed mixed-flow schedule, including restart and rotation. Capture PSS/RSS over time and at lifecycle checkpoints, Java/native GC, jank, crash/ANR, and playback/surface/callback outcomes.
6. Save raw samples and traces with hashes, sample counts, invalidation reasons, units, and a concise results summary. Keep missing metrics explicitly marked missing.

Until these receipts exist, C05 remains a plan only and cannot establish a baseline or support performance claims. C02/C03 and scenario-specific fixtures/instrumentation are prerequisites where noted; they do not replace the physical-device evidence.
