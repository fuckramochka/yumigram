# Native crash and memory-pressure acceptance

The Dec 26 diagnostic screenshot reports a native crash (Android exit reason
5) at 10:03:24, an earlier native crash and ten low-memory process exits (reason
3) that day. The user clarified the 10:03 crash happened with the app open.
Reason 3 is the OS's classification of a memory-pressure kill, not a diagnosis
of a leak. Reason 5 does not identify a module, thread, or native signal.
The app's report can include older installations; the header version alone
does not prove every exit happened in the current build.

T21 addresses independently verified lifetime hazards (not a proven crash
root cause): ownership of software gallery blur inputs/publication, lazy
visible gift shader creation and detach, closed media preview references and
receiver retirement, wallpaper-cache reference trim on genuine memory
pressure, and optional scalar exit diagnostics. No raw trace, message data,
user identifiers, forced garbage collection, image-cache-wide recycle,
permission or persistence changes are required.

## Device acceptance (not run by host tests)

- Test repeated profile opening, gallery swipe/resize/close, both hardware and
  software blur modes, animated gifts, rotation/background/resume and rapid
  profile changes. Confirm no blank/stale results and no crash.
- Open and close video previews (local video and supported storyboard source),
  including stale file completion and rapid reopen. Check no hidden preview
  resurfaces and normal playback still works.
- Compare idle and active memory samples (process PSS/RSS) over repeated
  identical runs, not a fabricated peak or a single one-off value. A device's
  low-memory exits may also reflect other apps or system pressure.
- Confirm OS trim is cache-only and active wallpaper content remains visible.
- Use existing diagnostic preview/save only with owner enablement. Capture
  time, reason, last sampled PSS/RSS, and importance if available. Exact native
  attribution requires a separately authorized, sanitized native crash
  diagnostic with matching build symbols; no raw tombstone is collected here.

Do not claim the crash solved or a measured memory improvement from host tests.

## T22 explicit private native report

The owner approved an optional, separate diagnostic action. The ordinary
OS exit history stays scalar-only and the ordinary text export keeps its existing
sanitized Java crash details; opening them, refreshing
the page, starting the client, or enabling ordinary diagnostics never opens
a native trace. The new action requires an additional explicit one-time
confirmation before worker admission. It chooses only the latest unambiguous
native crash (reason 5) of the app's exact main process and UID, within the
last seven days, on API 31+. Missing/evicted traces do not trigger a retry
against an earlier crash.

The parser reads at most 4 MiB, bounds thread entries and frame count, does not
materialize unknown submessages as strings, and excludes raw paths, addresses,
registers, thread IDs, free text, memory, command line, and log buffers. It
returns only numeric signal/code, an allowlisted literal module name, a
validated relative code offset and validated ELF build ID where present.
Unsupported ordering, invalid/oversized input, unavailable data and unrecognized
modules fail closed; no invented frames. The parser closes the stream. There
is no automatic file write, network request, or raw trace storage. Only the
immutable filtered report can be saved through the explicit document picker
after preview and owner validation. A historical exit is not attributed to the
current build without matching symbols/build ID.

Device acceptance after a native crash on a consenting test installation:
1. Open ordinary diagnostics and ordinary export; verify they don't read or
   display native trace frames. Test disable/cancel before consent.
2. Tap native report, decline the confirmation, then choose it again and accept.
   Check unavailable/evicted trace states, clear descriptions, and filtered
   output distinct from ordinary report. Do not infer a root cause from signal.
3. Rotate/navigate away, switch account, or disable diagnostics before queued
   read/preview/picker return. Late results must not be shown or saved.
4. Reopen, accept, review, cancel the save picker; verify no file is written.
   Repeat with a user-chosen document destination, verify only that preview's
   filtered text is written. Test wrong/stale result and write refusal.
5. Verify absence of raw buffers/paths/identifiers/automatic uploads in logs and
   saved text; match build ID/ABI with the exact binary before symbolization.

Only synthetic fixtures and scoped API36 compilation are possible in the host
environment; none of the above real-device acceptance is claimed.
