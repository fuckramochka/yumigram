# G08 — soak sampling and operator order

**Status: procedure only / NOT RUN.** This protocol refines the 45-minute G08 timeline in `media-soak-gate.md`. It defines warm-up and event ordering for a future physical-device run; it supplies no device, APK, fixture, playback, network, or memory result.

## Before timing begins

1. Complete the G08 preconditions: exact candidate APK and signer/package identity, supported physical ARM64 device identity, disposable synthetic account, app-ingestible hashed voice/round/music fixtures, fixed network profile, prepared output directory, and timestamped capture running. If any are missing, mark `BLOCKED` and do not start.
2. Record wall clock, battery, thermal state, screen state, current network profile, process state, and initial fixture cache state. Do not clear account data. If the measured run needs cold/uncached inputs, clear only the synthetic media cache and record that action before sampling.
3. Launch the app and exercise each route once for no more than 60 seconds as **unmeasured warm-up**: load/play/stop one voice item, one round item, and one music item. The goal is to settle class loading/player initialization and catch a broken fixture before the timed session. Do not include warm-up values in the 45-minute sample series. Record warm-up start/end and any error. If warm-up fails, stop and mark the run `FAIL` or `BLOCKED`, preserving the partial logs.
4. Return to the defined initial state, wait until thermal conditions meet the documented run plan, verify the capture process is still writing, and record timed-run T0. Keep memory sampling at 30-second cadence through T0 + 45 minutes or an invalidating stop.

Warm-up is not an additional soak pass. Keep its log and label it separately so the reviewer can distinguish initialization effects from timed samples.

## Fixed 45-minute playback order

Use the same named fixtures and declared cache state for every repetition and comparison. Keep playback volume, screen/refresh condition, power mode, app foreground state, and network profile constant except where a row explicitly changes them. Timestamp every transition and record current playback owner/generation if observable.

| T0 elapsed | Operation order | Observations to record |
|---|---|---|
| 00–05 | Voice V1: open → play → seek to a predeclared position → continue → pause/resume → stop. | Request/start/first-audio timestamps, seek result, stalls, error, completion/stop, owner ID. |
| 05–10 | Voice switch stress: start uncached V2 while V1 teardown/loading is pending; then issue V3, leaving V3 as final current item; stop. | Order and IDs for requests/callbacks, stale callback rejection, which item remains visible/audible, retry/errors, teardown completion. |
| 10–15 | Round R1: open → prepare → first frame → play with paired audio → seek if supported → pause/resume → stop. | Prepare/first-frame timestamps, A/V continuity, seek, stalls/drops, Surface owner/identity if observable, release. |
| 15–20 | Round switch stress: repeat with R2/R3; recreate Surface once by the documented rotation/recreate action while prepared or playing. | Old/new Surface attach/detach events, selected frame, callbacks after retirement, black/frozen frame, duplicate audio, crash/error. |
| 20–25 | Music M1: open → play → seek → pause/resume → stop. | Start/seek/progress, stalls, controls, owner ID and stop completion. |
| 25–35 | Handoff loop: voice → round → music, then music → voice → round. Allow each transition to settle before the next, but keep intervals/taps consistent across runs. | For each handoff: stop/release old owner, start new owner, gap/overlap, stale pause/error/progress, duplicate audio, duration and generation. |
| 35–40 | Network interruption: use declared uncached remote V4 or R4. Start load/playback, apply the predeclared network disconnect at a timestamp, observe the resulting stall/error/timeout, restore the same network, and invoke the documented retry once. | Disconnect/restore times, request/current owner, reported failure, retry count, recovery/first resumed data, final content identity, duplicate or stale callbacks. |
| 40–45 | Lifecycle and cleanup: lock/unlock once during current playback, return to app, stop current item, wait for stop/release, then reopen and stop one known fixture. | Screen/lifecycle times, current owner on resume, final stop/release completion, no retired owner resume, responsive controls, app crash/ANR/log errors. |

Do not switch to a different fixture, network, or cache state mid-phase unless required by the row. Record deviations with timestamps and do not silently restart the clock. If a condition changes outside the intended network/lifecycle intervention, classify affected intervals as invalid and retain them.

## Sampling and event alignment

- Memory sampler: timestamp a process memory capture every 30 seconds against the same monotonic/UTC reference used in the operator log. Keep raw captures; summarize PSS, Java/native heap, RSS, and GC only when directly available. Mark unavailable counters as unavailable.
- Event log: one row per open/request, prepare, first frame/audio, seek, pause/resume, handoff, network action, failure/retry/recovery, lock/unlock, stop/release, and invalidation. Include fixture digest/cache state, current owner/generation, event timestamp, outcome, and evidence file reference.
- Counters: capture app playback stalls/rebuffering/dropped frames and error/reconnect counters at each phase boundary and at T0/T0+45. Do not infer them from memory snapshots or log absence.
- Battery/thermal: record at T0 and T0+45 and whenever throttling/charging/power mode changes. Thermal instability invalidates performance comparisons; preserve reliability observations separately and explain the impact.
- Keep a capture-gap list with interval start/end, lost sampler/logcat connection, command exit/status, and the affected samples. A missing interval is not interpolated.

Suggested operator event-log header:

```text
utc,elapsed_s,scenario,event,fixture_id,fixture_sha256,cache_state,network_state,owner_generation,player_or_surface_id,result,stall_or_drop,error,retry_count,evidence_path,notes
```

## Stop and post-soak cleanup

At T0 + 45 minutes (or a documented early stop):

1. Stop current playback once through the normal UI/API path. Record stop request and completed release/owner-retirement events. Do not force-stop during the measured phase unless the stop condition itself is being recorded.
2. Capture final playback/error/drop counters, process memory, app version/installed package identity, battery and thermal state, and a final filtered log snapshot. Preserve the continuous logcat and any native crash/tombstone. Record whether any owner, listener, Surface, foreground playback service, or notification remains active after stop; only use observable diagnostics, and mark unobservable fields as such.
3. Wait a fixed 60 seconds with the app idle and capture one additional memory/owner snapshot as **post-soak cleanup observation**, outside the timed 45-minute window. Record whether memory settles, playback stays stopped, callbacks/errors continue, and foreground/service/notification ownership clears as expected.
4. Close the app normally after the observation. If the system must be returned to its starting network/cache state, do so only after evidence capture and record each cleanup action. Never clear user/account data; remove only disposable synthetic test files as permitted by the fixture setup.
5. Hash the receipt folder artifacts and link them from the G08 receipt. Preserve raw data before writing summaries. A device disconnect, crash, unrecoverable hang, unsafe thermal state, or exposure of non-synthetic data marks the run `INVALID` or `FAIL`, with partial evidence retained.

## Receipt additions

Add these fields to each G08 session receipt:

```yaml
warmup:
  start_end_utc: NOT_RUN
  routes_and_fixtures: NOT_RUN
  excluded_from_timed_samples: true
  outcome_or_blocker: NOT_RUN
timed_sampling:
  t0_utc_and_clock_reference: NOT_RUN
  memory_cadence_and_capture_gaps: NOT_RUN
  fixed_workload_order_version: g08-sampling-order.v1
  phase_event_log_uri_sha256: NOT_RUN
  network_disconnect_restore_retry_times: NOT_RUN
post_soak:
  stop_release_observation: NOT_RUN
  idle_observation_seconds: 60
  memory_owner_service_notification_snapshot: NOT_RUN
  cleanup_actions: NOT_RUN
artifact_manifest_uri_sha256: NOT_RUN
```

## Gate boundary

This sequence only makes a future G08 run more repeatable. It cannot establish owner-generation safety, codec compatibility, memory stability, retry correctness, or retirement readiness until the exact physical-device run is completed and independently reviewed under `media-soak-gate.md`.
