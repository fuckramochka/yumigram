# G04 range math: parity gaps

**Disposition: isolated helper only; Java parity and any stream integration are not established.** The backlog asks for exact bounds and range decisions while preserving native file and close ownership. `range_math.rs` implements three pure calculations and the candidate note reports 4 range unit tests (14 crate tests total). Those checks establish helper behavior only.

## What the candidate covers

- Initial remaining budget from document size, position, and optional request cap.
- Read count capped by remaining bytes.
- Remaining bytes recalculated after switching to a finalized file, capped by file length and the original requested length after transferred bytes.

## Gaps against `FileStreamLoadOperation`

- There is no Java differential harness for `open()`/`read()` arithmetic, including `C.LENGTH_UNSET`, negative/out-of-range position, zero length, exact EOF, and request shorter or longer than the document.
- The finalized-file helper uses saturating subtraction for `requested_length - bytes_transferred`; Java performs ordinary `long` subtraction and `Math.min`. Confirm returned values and, especially, the resulting EOF decision for already-exhausted/over-transferred requests before claiming parity.
- Open-time logic and finalized-file replacement have distinct branches. No fixture proves the helper inputs match actual `currentOffset`, current file length, and cumulative `bytesTransferred` across repeated reads and file replacement.
- `FileLoadOperation.getDownloadedLengthFromOffsetInternal()` supplies a separate availability decision. With a finished operation it returns the requested chunk length; while unfinished it uses the not-loaded ranges to return zero inside a missing range, the contiguous prefix before the next missing range, or a downloaded-bytes/file-size cap. `read()` queries this before touching the file and may replace the load operation and query again. G04 has no corresponding model or oracle coverage for this decision.
- A missing completed path is retried for up to five seconds, while a present but unreadable advertised range throws `EOFException`; failed/canceled operations throw `IOException`. These are control/error outcomes, not arithmetic in `range_math.rs`.
- The helper does not cover downloaded-range availability, re-request/replacement of `FileLoadOperation`, file publication/rename races, locking, wake-up/latch behavior, timeout, interruption, transfer callbacks, failure propagation, premature EOF, or close/detach semantics.
- No decoder/Media3 observation proves that returning the same byte budget preserves seek/read behavior in the real stream. No owner-approved integration seam or physical-device receipt exists.

## Evidence needed to advance

1. Build a Java-oracle table for initial open and each finalized-file switch, covering unset/finite request, start/end/out-of-range positions, zero request, short/long file, and `bytesTransferred` below/equal/above request length. Record exact internal values and externally visible EOF/error outcome; Java can hold negative `bytesRemaining` after ordinary subtraction, while the helper clamps that value to zero.
2. Add a separate deterministic table for availability states: finished, unfinished with no range map, offset within a missing range, before the next missing range, and beyond downloaded/file bytes. Include the replacement-operation re-query path; compare Java and Rust outputs at each transition if the pure boundary is expanded.
3. Add deterministic cases for multi-read advancement and file replacement at the current offset; compare Java and Rust outputs at each transition. Use the repository source as oracle and record source revision.
4. Keep stateful I/O in `FileStreamLoadOperation`. Any proposed use of this helper must show that it only replaces matching arithmetic, with Java retained as owner for load operations, file handles, waits, callbacks, errors, and close.
5. Before integration/retirement, attach a same-APK Android receipt for seek, streaming-to-final-file transition, incomplete EOF, cancellation/close, and fallback behavior, plus owner approval. Device/runtime evidence is currently absent.

References: backlog G04 and masterplan media boundary; `range-math-candidate.md`; `media-baseline.md`; `media-adapter-boundary.md`; `TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java`.
