# G08 — physical media soak gate

**Verdict: NOT RUN / NOT SATISFIED.** Checked on 2027-01-01: `adb devices -l` reported `List of devices attached` with no device rows. No APK, codec, network, playback, memory, or endurance run was performed for this receipt. The commands and checklist below are prepared for a later physical-device run; they are not results.

## Gate scope

Run one 45-minute continuous session on a supported physical Android ARM64 device. Exercise voice, round video, and music playback, including owner handoffs and a real network interruption/recovery. Capture process memory every 30 seconds and retain raw device logs. Repeat against a baseline APK only when a byte-identical device and equivalent fixture/cache/network conditions are available; identify each APK separately and do not combine results.

Use a disposable synthetic test account and synthetic media only. Do not put real account data, message contents, credentials, or private media in the receipt or artifacts. The current G02 corpus (`Tools/rust-migration/media-fixtures/manifest.json`) has three 100 ms PCM WAV files and four individual PPM frames. The PPMs are not a video/container fixture, and the corpus is not established as directly playable by the Android app. Before the run, prepare app-ingestible synthetic voice, round-video, and music fixtures and record their IDs and SHA-256 digests. Do not claim that G02 alone supplies the required app fixtures.

## Preconditions

- [ ] Supported physical ARM64 device attached by ADB. Record model, serial alias (redact the serial in shared reports if needed), Android API/build fingerprint, ABI, page size, refresh rate, and build ID.
- [ ] Exact APK selected and installed. Record source commit/tree, package/version/flavor, signer certificate SHA-256, APK byte size and SHA-256, and ABI list. Do not infer APK identity from a build log.
- [ ] Disposable synthetic account and app-ingestible synthetic fixture IDs/digests ready. Record whether each item is cached or uncached.
- [ ] Device starts at a stable thermal state; record battery and thermal state. Record the intended network profile and a safe way to interrupt and restore it.
- [ ] Playback routes expose observable start/stop/error/reconnect events or an operator log is kept with timestamps and owner/generation identifiers where available.
- [ ] Host has `adb`, `sha256sum`, and `date`; output directory has enough space for timestamped memory dumps and logcat.

If any precondition is missing, mark the run `BLOCKED` or `NOT_RUN`, name the missing item, and stop. A connected emulator is not a physical-device result.

## Prepared host capture

Set these values from the actual test setup; do not invent a package, serial, or APK path. Keep the shell running for the entire manual session. The loop writes a timestamped `dumpsys meminfo` snapshot every 30 seconds, and logcat is captured concurrently. It does not automate playback or network changes.

```bash
set -euo pipefail
SERIAL='REPLACE_WITH_ADB_SERIAL'
PACKAGE='REPLACE_WITH_APPLICATION_ID'
APK='REPLACE_WITH_EXACT_APK_PATH'
OUT='REPLACE_WITH_EMPTY_RECEIPT_DIRECTORY'

mkdir -p "$OUT"
adb -s "$SERIAL" get-state
adb -s "$SERIAL" shell getprop ro.product.model | tee "$OUT/device-model.txt"
adb -s "$SERIAL" shell getprop ro.build.fingerprint | tee "$OUT/build-fingerprint.txt"
adb -s "$SERIAL" shell getprop ro.build.version.sdk | tee "$OUT/android-api.txt"
adb -s "$SERIAL" shell getprop ro.product.cpu.abi | tee "$OUT/primary-abi.txt"
adb -s "$SERIAL" shell getconf PAGE_SIZE | tee "$OUT/page-size.txt"
sha256sum "$APK" | tee "$OUT/apk-sha256.txt"
stat -c '%s bytes %n' "$APK" | tee "$OUT/apk-size.txt"
git -C /home/user/yumigram rev-parse HEAD | tee "$OUT/source-commit.txt"

adb -s "$SERIAL" logcat -c
adb -s "$SERIAL" logcat -v epoch >"$OUT/logcat.txt" 2>&1 &
LOGCAT_PID=$!
stop_capture() {
  kill "$LOGCAT_PID" 2>/dev/null || true
  wait "$LOGCAT_PID" 2>/dev/null || true
}
trap stop_capture EXIT INT TERM

end=$(( $(date +%s) + 2700 ))
while [ "$(date +%s)" -lt "$end" ]; do
  stamp=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  {
    printf '\n===== %s =====\n' "$stamp"
    adb -s "$SERIAL" shell dumpsys meminfo "$PACKAGE"
  } >>"$OUT/meminfo-samples.txt" 2>&1
  sleep 30
done
```

This command captures process memory snapshots and logcat only. Separately record app-side playback/stall/drop counters and the operator's route/event timestamps. Preserve failed commands and their stderr in the run folder. Do not clear app data; if cache state must change, clear only the synthetic media cache and record exactly what was done.

## 45-minute operator timeline

Keep the app in the foreground unless a row explicitly changes lifecycle state. Record exact wall-clock start/end time for each phase and any deviation.

| Elapsed | Scenario | Required actions and observations |
|---|---|---|
| 00–05 min | Voice | Play synthetic voice fixture; observe start, steady playback, seek, pause/resume, stop, owner/generation and error counters. |
| 05–10 min | Voice transition | Repeat short voice starts/stops and rapid A→B→C fixture switches while a prior uncached load is pending. Confirm only the current item owns visible state; record stalls/errors. |
| 10–15 min | Round video | Play synthetic round-video fixture; observe first frame, audio/video continuity, seek if supported, pause/resume, stop, frame drops and Surface lifecycle. |
| 15–20 min | Round transition | Repeat round-video start/stop and rapid fixture switch; include one rotation or documented Surface recreation. Record stale callbacks, black/frozen frame, duplicate audio, or crash. |
| 20–25 min | Music | Play synthetic music fixture; observe steady playback, seek, pause/resume and controls. Record stalls and owner/generation. |
| 25–35 min | Handoffs | Repeat voice→round→music and music→voice→round handoffs. Confirm old callbacks do not pause/replace the new item; log every switch and any gap, duplicate playback, or error. |
| 35–40 min | Network recovery | With an uncached synthetic remote voice or round item, interrupt network during load/playback, observe failure/retry, restore network, and verify recovery belongs to the current item. Record the network action and timestamps. |
| 40–45 min | Lifecycle | Lock/unlock once, resume playback, then stop and reopen a fixture. Confirm controls and playback remain responsive and no retired owner resumes. |

Do not force outcomes by repeatedly tapping through a fault. Record what happened and preserve logs. Stop early on a crash, unrecoverable hang, unsafe thermal state, unexpected real data exposure, or a device/ADB disconnect; mark the session `INVALID` or `FAIL`, retain partial artifacts, and state why.

## Evidence to retain

- The output directory from the capture block, plus APK provenance and signer certificate digest.
- A timestamped operator event log with scenario, fixture digest, cached/uncached state, network/lifecycle actions, playback result, owner/generation (if observable), stall/rebuffer, dropped frames, and errors.
- Start/end battery and thermal state; app-side counters; any crash/native tombstone or relevant system log. Redact identifiers and remove unrelated personal data before sharing.
- Memory samples at approximately 30-second intervals. Report PSS, Java heap, native heap, and RSS where the dump provides them; note absent counters instead of estimating them.
- Any trace and its exact capture command, or an explicit `not captured` entry. Record collection failures and invalidations.

The three scripts in `Tools/media-stability-tests/README.md` are synthetic source checks. They can be run separately as preflight, retaining command, exit code, and stdout/stderr, but they do not replace any item above. `Tools/player-tests/run-endurance.sh` is also a host callback harness, not a device media soak.

## Receipt

Copy this block once per APK/device session. Leave fields blank or `NOT RUN` until observed; never fill measured results from expectations.

```yaml
gate: G08
status: NOT_RUN # NOT_RUN | BLOCKED | INVALID | FAIL | PASS
run_started_utc: NOT_RUN
run_ended_utc: NOT_RUN
source_commit_tree: NOT_RUN
apk_path_or_artifact_id: NOT_RUN
apk_sha256_bytes: NOT_RUN
package_version_flavor: NOT_RUN
signer_certificate_sha256: NOT_RUN
abi_build_id: NOT_RUN
device_model_api_fingerprint_page_size_refresh_rate: NOT_RUN
fixture_ids_sha256_and_cache_state: NOT_RUN
test_account: "synthetic-disposable | NOT_RUN"
network_profile_and_interruption: NOT_RUN
thermal_battery_start_end: NOT RUN
duration_minutes: NOT RUN
scenarios_completed_and_elapsed_times: NOT RUN
playback_owner_generations_and_events: NOT RUN
memory_sample_path_and_interval: NOT RUN
pss_java_native_rss_summary: NOT RUN
stall_rebuffer_drop_error_and_reconnect_results: NOT RUN
crash_native_log_trace_paths: NOT RUN
commands_exit_codes_and_stderr_paths: NOT RUN
deviations_invalidations_or_blocker: NOT RUN
operator_reviewer: NOT RUN
```

**Pass rule:** all timeline rows complete across 45 minutes on the identified physical device with exact APK and fixture identity, no unexplained crash/hang/stale-owner behavior, network recovery observed, memory samples retained, and logs/counters sufficient to review. Mark any omitted scenario `NOT RUN`; partial evidence never becomes a pass. Baseline/candidate comparisons are valid only when device, APK role, fixture, cache/network profile, capture cadence, and thermal conditions are recorded and comparable.

## Current environment receipt

```yaml
checked_date: 2027-01-01
command: adb devices -l
result: "List of devices attached; no device rows"
device_available: false
physical_media_soak: NOT_RUN
memory_capture: NOT_RUN
apk_identity: NOT_RUN
reason: "No ADB device attached in the current environment."
```

Related evidence: [G01 media baseline](media-baseline.md), [G05 playback owner stress matrix](playback-owner-stress.md), and [C09 media memory profile](media-memory-profile.md).
