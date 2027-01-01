# G10 — caller inventory plan for a future retirement proposal

**Status: inventory plan only; no removal approved.** Current source paths and symbols below are the concrete call surface found by read-only source search. They are not an approved deletion list. Any retirement must name one bounded slice and retain unrelated recording, playback, stream, call, ABI, and Android lifecycle owners.

## Current source call surface

| Legacy surface | Current Java/native path | Potentially in-slice only if a waveform slice is separately approved | Must remain outside a waveform deletion proposal |
|---|---|---|---|
| Message waveform API | `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java`: `public static native byte[] getWaveform(String path)`; `generateWaveform(MessageObject)` obtains the message path, schedules on `Utilities.globalQueue`, calls `getWaveform(path)`, then applies/stores waveform and posts `replaceMessagesObjects` after pending-request ownership check. | The native declaration/call inside the `generateWaveform` request path could be a caller to replace only after all message-waveform use sites are enumerated, candidate parity and stale-request behavior pass, and owner approval identifies the exact replacement. | The public `MediaController` class, message scheduling/dedup, file path resolution, waveform attribute update, storage write, notification delivery, and account/message ownership. They are not waveform math. |
| Native implementation and recorder alias | `TMessagesProj/jni/audio.c`: `Java_org_telegram_messenger_MediaController_getWaveform` around line 549 opens/decodes the Opus path and emits the packed waveform; `Java_org_telegram_utils_recorder_audio_AudioRecorderNative_nGetWaveform` around line 1790 delegates directly to the former. | The message native body and alias are possible deletion targets only if every caller is migrated, a replacement owns both supported uses, the alias has no external/JNI reflective consumer, and packed bytes/error semantics are proven identical. | `cropOpusFile`, `nCreate`, `nWriteFrame`, `nFlush`, `nFinish`, `nDestroy`, Opus encoding, native audio helpers, and the rest of `audio.c`. They are separate recorder/codec functions. |
| Recorded preview waveform | `TMessagesProj/src/main/java/org/telegram/utils/recorder/audio/AudioRecorderNative.java`: package-private static `getWaveform(path)` calls `nGetWaveform(path)`. `AudioRecordingSession.preparePreview()` calls it on `fileExecutor`, then posts to the main handler and applies result only while entering preview. | This call can be in scope only if recording preview is explicitly included in the retired feature slice and preview file-generation/state/cancellation checks remain with `AudioRecordingSession`. | `AudioRecordingSession`, its `fileExecutor`, output generation, preview state, listener delivery, preview `VideoPlayer`, and session cleanup. |
| Final recording waveform | Same `AudioRecorderNative.getWaveform(path)` call from `AudioRecordingSession.finishFinalGeneration()` on `fileExecutor`; completion is posted to main and validated against `FINISHING` and output generation before publishing the result. | This call can be in scope only if final waveform generation is included, recording output and generation identity remain authoritative, and cancellation/stale completion behavior is covered. | Recording capture/encoding, file finalization, minimum-duration rejection, `complete()`, generated document/MediaController send path, and lifecycle release. |
| Playback / live visualizer PCM | `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java`: `AudioPcmListener`, `setAudioPcmListener`, PCM sink and `AudioVisualizerDelegate`/epoch lifecycle; callers include the MediaController music/profile visualizer path (for example around 4112–4113) and other call sites found by exact-symbol search. | **Not** a `getWaveform(path)` caller and not part of a waveform-kernel removal. A separate visualizer slice would need its own contract and caller inventory. | Decoder callback thread/buffer lifetime, visualizer cadence, Surface/ExoPlayer/player ownership and delegate retirement. Do not redirect these callbacks to waveform code. |
| Streaming / playback owners | `FileStreamLoadOperation` is the Media3 `DataSource`/`FileLoadOperationStream`; `VideoPlayer.preparePlayer*()` loads/prepares content; `MediaController.playMessage`, `playerNum`, callbacks and `cleanupPlayer` own routing and invalidation. | None for a waveform-only proposal. G04 pure arithmetic is not a replacement for the read owner. | Range reads, available-byte checks, waits/wakes, operation replacement, file handles, EOF/errors, retry, decoder, player, callbacks, audio focus, MediaSession, service, surfaces, and teardown. |
| Calls / recording beyond waveform | `AudioCapture` and `AudioRecorderNative` encoder calls; `AudioRecordingSession`; `RoundVideoSession`; `VoIPService`, `NativeInstance`, and tgcalls/WebRTC call path. | None unless a later distinct slice is approved. | Capture/encoding, round-video production, call engine, signaling, camera/audio routing, Bluetooth, foreground service, native lifecycle and codec implementations. |

This table is an initial source crosswalk, not proof of complete reachability. JNI name binding, overloads, reflection, generated sources, build variants, and submodule/native references need a complete audit for the exact frozen tree before a caller count or deletion diff can be approved.

## Exact inventory procedure for a future frozen candidate

1. Freeze and record `git rev-parse HEAD`, tree, recursive submodule SHAs, dirty state, build variants, and source archive/hash. Preserve the reviewed tree; do not inventory a moving checkout.
2. Search exact symbols and aliases, then inspect all call/registration edges: `getWaveform`, `nGetWaveform`, `generateWaveform`, native JNI export names, `AudioRecorderNative`, `AudioPcmListener`, and `AudioVisualizerDelegate`. Save commands/output with hashes. Search Java/Kotlin/C/C++, generated bindings, manifests/keep rules, Gradle/CMake source lists, `System.loadLibrary`/registration tables, reflection/string names, tests and all supported flavors/ABIs.
3. Trace each live caller from entry to observable side effect, including async executor, file/path lifetime, owner/account/message or recording generation, UI/storage apply and cancellation. Label message-waveform versus preview versus final recording distinctly; do not infer one API use is the only use.
4. For each symbol, mark `IN PROPOSED SLICE`, `RETAIN`, or `UNRESOLVED` with reason and owner. Any unresolved dynamic/native caller blocks deletion. Confirm symbols absent/present in the exact built APK and packaged ELF/symbol map; source-only search cannot establish shipped reachability.
5. Only after candidate reaches `RUST_DEFAULT` with accepted parity, lifecycle, error, performance, device and ABI evidence, attach the exact deletion diff, removed/retained caller map, independent review, two stable release receipts, rollback receipt, and explicit owner approval per [G10 change-set fields](g10-retirement-change-set-fields.md).

## Initial search commands to capture later

Run from the frozen repository root and save raw output with the commit/tree identity. These are starting points, not a complete caller proof:

```sh
rg -n --glob '*.{java,kt,c,cc,cpp,h,hpp}' \
  'getWaveform|nGetWaveform|generateWaveform|AudioRecorderNative' \
  TMessagesProj TMessagesProj_App TMessagesProj_AppStandalone
rg -n --glob '*.{java,kt,c,cc,cpp,h,hpp}' \
  'AudioPcmListener|setAudioPcmListener|AudioVisualizerDelegate|setAudioVisualizerDelegate' \
  TMessagesProj TMessagesProj_App TMessagesProj_AppStandalone
rg -n 'JNIEXPORT.*getWaveform|JNIEXPORT.*nGetWaveform|Java_.*(getWaveform|nGetWaveform)' \
  TMessagesProj/jni TMessagesProj/src
```

Expand scopes to the actual checked-out submodules and generated/build inputs. Keep binary matches and unsupported/missing search roots in the report rather than silently omitting them.

## Removal diff boundary and receipt fields

For a future approved slice, attach a machine-readable caller matrix and a binary patch. A proposed removal row should name the exact symbol/path and replacement. Do not delete the surrounding class/file if it still owns non-slice behavior.

```yaml
status: NOT_RUN # NOT_RUN | BLOCKED | REVIEW | APPROVED | REJECTED
slice_id_and_scope: NOT_RECORDED
source_commit_tree_recursive_submodules: NOT_RECORDED
dirty_state_and_supported_variants: NOT_RECORDED
search_commands_outputs_and_sha256: NOT_RUN
caller_inventory_uri_sha256: NOT_RECORDED
unresolved_dynamic_jni_reflection_or_variant_references: NOT_RECORDED
per_caller_rows: [] # path, symbol, owner, edge, contract, disposition, replacement, evidence
candidate_rust_default_apk_sha_package_version_signer_abis: NOT_RECORDED
packaged_native_symbols_build_ids_and_tool_output: NOT_RECORDED
parity_lifecycle_error_performance_device_receipts: NOT_RECORDED
two_stable_release_receipt_uris_and_sha256: NOT_RECORDED
rollback_artifact_and_supported_device_receipt: NOT_RECORDED
exact_deletion_patch_binary_sha256: NOT_RECORDED
exact_deleted_paths_symbols_and_retained_owners: NOT_RECORDED
independent_reviewer: NOT_RECORDED
owner_approval_for_exact_change_and_apk_sha: NOT_RECORDED
```

**Current decision:** no legacy caller is approved for deletion. The evidence above identifies likely waveform call paths for future review and explicit exclusions; it does not establish an obsolete implementation, complete call graph, or safe change set.

Sources: `media-retirement-review.md`, `g10-retirement-change-set-fields.md`, `g10-criteria-crosscheck.md`, `g07-owner-guard-review.md`, `g06-callsite-crosswalk.md`, `record-call-compatibility.md`, and the source paths named in this report.
