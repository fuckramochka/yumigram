# A04 — runtime owner gate checklist

Use this checklist per candidate slice. The source crosswalk names current entry points; this checklist asks what a device receipt must prove before runtime ownership changes.

## Required before changing the writer

- [ ] Name one legacy runtime writer for the slice, its event queue/thread, and every caller that can mutate the same state.
- [ ] Name the candidate owner and the exact function boundary. Input is an immutable snapshot with bounded sizes; no `Activity`, `View`, or mutable Java object crosses the boundary.
- [ ] Define a request identity tuple: stable domain owner, account/session lifecycle generation where relevant, request sequence, and candidate build identity. Do not treat an account slot, query token, list-load token, or stable object ID as interchangeable generations.
- [ ] Define who may commit the result. The legacy owner remains the only writer until a documented switch; callbacks must revalidate owner, generation, and request sequence immediately before applying effects.
- [ ] Define cancellation, duplicate, stale-result, candidate error, missing-library, and fatal-crash behavior separately. A process-fatal native error cannot return to Java in the same process.
- [ ] Specify the legacy path for each recoverable failure, including whether it can consume the same snapshot without re-reading mutable state or repeating I/O.
- [ ] Preserve existing observable callbacks, ordering, IDs, and data writes. Candidate calculations do not acquire ownership of playlist, playback, stream, draw, gesture, MTProto, or storage effects by implication.

## Runtime evidence required

- [ ] Bind the receipt to exact source/tree hashes, candidate and baseline APK SHA-256, package/version/signer/ABI, native library build IDs, device/API, fixture hash, and command.
- [ ] Exercise both implementations on the same frozen inputs. Record output and side-effect hashes, callback order/thread, active owner, request/account generations, and fallback reason.
- [ ] Barrier-control overlap cases: old request completes after newer request, account/session replacement, stop/reopen, cancellation, duplicate callback, and candidate failure. Show stale work cannot commit.
- [ ] Verify one writer under success, no-op, Java fallback, and restart-after-crash paths. Confirm fallback neither duplicates writes nor changes UI/data behavior.
- [ ] Repeat install-over and rollback cases against isolated synthetic data. Record before/after canaries and verify unrelated accounts remain unchanged.
- [ ] Capture performance for the full caller-to-result path, including bridge, copies, queue delay, owner revalidation, fallback, UI apply, allocations, and frame impact. A faster kernel alone does not pass.
- [ ] Have the source owner and an independent parity reviewer sign the same artifact-bound receipt.

## Status at this checkpoint

**NOT RUN / NOT SATISFIED.** Static owner crosswalks exist for the bounded music, media, Profile/Orbit, and MTProto surfaces, but there is no integrated candidate APK, runtime generation proof, same-input device differential, or tested fallback receipt. Keep the existing runtime owners authoritative until the slice-specific rows above have evidence.
