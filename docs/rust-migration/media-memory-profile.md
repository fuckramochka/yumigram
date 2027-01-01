# C09 — media / idle memory profile

**State: NOT MEASURED.** Source/fixture inventory only. `adb devices -l` returned no attached device in this environment. No PSS, heap, native allocation, stall, energy, or playback measurement is claimed here.

## Existing evidence and tools

- `Tools/media-stability-tests/README.md` gives three JDK 17+ synthetic checks: `check_playback_error_owner.py`, `check_voice_visualizer.py`, and `check_round_stream.py`. They exercise extracted production code against synthetic boundaries, not a decoder, device, codec, network, or crash stack.
- G02 generated deterministic synthetic inputs under `Tools/rust-migration/media-fixtures/`: three short 8 kHz PCM WAV files and four PPM frames. The PPM files are individual frames, not a video/container fixture. Generator and manifest: `generate.py`, `manifest.json`.
- G01 identifies lifecycle owners: `FileStreamLoadOperation`, `VideoPlayer`, and `MediaController`. Profile only around these routes; do not create a second playback or download owner.
- Keep idle, voice, round-video, and handoff results separate. Rust kernel measurements are not substitutes for whole-app/device measurements.

## Capture procedure when a physical ARM64 device is available

1. Record exact APK SHA-256, package/version, signing certificate fingerprint, ABI, build type, build ID, device model, Android build, page size, refresh rate, battery/thermal state, and exact source HEAD. Use the same APK for baseline and candidate comparisons where applicable.
2. Use a fresh synthetic test account and the checked-in fixture corpus. Never include real messages or media. Record whether media is cached or uncached.
3. Before each run, force-stop the app, clear only the test app's synthetic media cache if the scenario requires it, wait for a stable thermal state, and record the initial process state. Do not clear account databases.
4. Capture a 5-minute idle baseline, then 10-minute voice playback, 10-minute round-video playback, and a 5-minute voice↔round↔music handoff sequence. Repeat each scenario 5 times in alternating baseline/candidate order. Include screen on/off as separate labeled scenarios.
5. Record Java heap, native heap, PSS, GC count/time, process RSS, playback stalls/rebuffering, dropped frames, CPU time, and battery delta at start and every 30 seconds. Capture Android system traces for at least one complete run per scenario and retain raw output with device/build metadata.
6. Run the three synthetic stability scripts first and retain command, exit code, and stdout/stderr. A passing script is source-level evidence only; it does not make the device run pass.

Suggested shell capture (adapt package and device serial from the actual test setup; do not invent values):

```sh
adb devices -l
adb shell dumpsys meminfo <package>
adb shell dumpsys batterystats --charged <package>
adb shell dumpsys gfxinfo <package> framestats
```

Pair these snapshots with a timestamped Perfetto/system trace and app-side playback/stall counters. `dumpsys` snapshots alone do not establish transient peaks, attribution, or codec correctness.

## Receipt template

```yaml
status: NOT_RUN
commit: ""
apk_sha256: ""
package_version_cert_fingerprint: ""
abi_build_id_page_size: ""
device_android_refresh_rate: ""
thermal_battery_start_end: ""
scenario: "idle | voice-cached | voice-uncached | round-cached | round-uncached | handoff | screen-off"
fixture_sha256: ""
run_order_and_repeat: ""
commands_exit_codes: []
raw_trace_paths: []
samples_csv: ""
pss_heap_native_heap_rss_gc: ""
cpu_battery_stalls_dropped_frames: ""
deviations_or_invalidations: ""
reviewer: ""
```

Do not compare runs if package/certificate/build, fixture, device state, cache state, thermal conditions, or capture intervals differ without explicitly marking the comparison invalid. A C09 pass requires attached-device receipts and raw traces for every required scenario; this document and synthetic tests are not a pass.
