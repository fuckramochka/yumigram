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
