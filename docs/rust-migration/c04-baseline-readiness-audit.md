# C04 — Music baseline readiness

**Status: NOT RUN / NOT SATISFIED.** `music-baseline-trace.md` is a capture plan, not a baseline result. The current `adb devices -l` lists no device, so the Java/UI route, frame timing, and B06 baseline have not been measured.

## Acceptance cross-check

Backlog C04 depends on C01 and C03 and requires the exact UI/worker route, snapshot and diff timing, and B06 baseline. The existing plan covers cold/warm dialog open, query/debounce, categories and grouping; separates snapshot/project, DiffUtil, UI apply/bind and end-to-end interaction; requires a seeded synthetic corpus, repeated runs, raw Perfetto data, thermal invalidation notes, and summary statistics. This is appropriately scoped for C04. The plan's suggested 10 measured repetitions is a capture floor; C01's stronger paired whole-app comparison requirements still apply to any baseline/candidate claim.

## What can run now

- Source-route inspection is possible for `MusicLibraryDialog`, `MusicLibraryFilter`, and the listed tests. This identifies marker candidates only; it produces no latency or frame evidence.
- `adb` is installed at `/usr/bin/adb`, but there is no attached device. No Android Perfetto capture or UI replay can run in this state.
- C03's seeded fixtures/manifest should be selected and frozen before capture. The exact corpus seed, count, distribution and digest must be recorded; no personal music library is needed.
- The current document does not provide an exact invoked capture command or trace artifact location yet. Choose the supported device's capture route and record tool/version and clock domain in the receipt before starting a run.

## Required prerequisites and receipt

1. Attach a supported physical device; record model/RAM, Android build/API, ABI/flavor, observed refresh rate, battery/power and thermal state.
2. Identify the unchanged Java baseline by commit/tree and APK SHA-256; use a release-like build and synthetic test account/corpus. Record C03 fixture ID/seed/count/manifest digest.
3. Freeze repeatable steps for cold and warm open, query/debounce (including empty and representative long query), category/group change, and playlist route. Keep baseline trace before any implementation change.
4. Preserve raw trace and sample artifacts with paths and SHA-256; record warmups, total/valid/invalidated iterations and reasons; summarize snapshot, project, diff, UI apply/bind and end-to-end latency with median, p90 and spread, plus frame misses/jank and CPU/memory where available.
5. Record reviewer/date and explicit `NOT APPLICABLE` reasons for unavailable metrics. Host Java tests or historical host numbers do not satisfy C04.

No trace, benchmark, or test was run for this readiness audit. C04 stays NOT STARTED until the physical-device receipt exists; C10 remains unscored.
