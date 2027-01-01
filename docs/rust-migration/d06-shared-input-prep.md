# D06 shared-input preparation

This note binds the known tie-fixture issue to source identities and a future Java/Rust shared-input case. It records preparation only; no tests or source edits were made.

## Source identities

- Checkout baseline: `c350160e9194215f36eabc895b7c34a916b4791c` (`optimization`).
- Java helper at baseline: `TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryFilter.java`, Git blob `f11bfc8b8439f76bedcfee6792d7f92099ed56fe`. The working file is unchanged from that blob.
- Test at baseline: `Tools/player-tests/MusicLibraryFilterTest.java`, Git blob `cfba97039aef0774c1a3203fa749c1a1bc187dbf`. The current file is locally modified; its SHA-256 is `c6a3112ee63fcede3e3cfd99859d6a9cf2d384d11f29a78f763b5f185f9311d5`.
- Isolated Rust candidate: `TMessagesProj/jni/yumi-core/src/music_index.rs`, working SHA-256 `be1fdfaf4c0a633a2a47c927c8ae57c85a63849752a1ad327b3be7bb6649e3f6`.

The baseline test file has no tie assertion. The new Java tie assertion exists only in the local modification, so its source hash and status must travel with any fixture receipt. A Java helper source snapshot is not by itself a frozen expected-output corpus or proof that the production dialog's full behavior is captured.

## Cases to bind

| Case | Input order and metadata | Category | Expected ordered fixture keys | Current evidence |
|---|---|---|---|---|
| Java artist tie candidate | `tieZ`: id 8, title Z, author Artist, album Shared; then `tieA`: id 9, title A, author Artist, album Shared | `ARTISTS` (4), selected group `Artist`, empty query | `tieZ`, `tieA` (stable source order for equal author keys) | Current modified Java test calls `snapshot(..., ALL)` at the tie case, so it does not invoke the artist comparator. No run. |
| Rust album tie unit case | id 9/title Z/author A/album Same; id 4/title A/author A/album Same; second distinct id-4 input with the same fields | `ALBUMS` (5), selected group `Same`, empty query | source keys `albumZ`, `albumA1`, `albumA2` | Rust test sorts equal album keys and checks values `[9,4,4]`. It is not the Java artist case, and numeric values alone do not distinguish duplicate ids. |

For a shared case, use stable fixture keys or source indices for identity; do not compare only track IDs. Keep the source order explicit. Feed byte-identical normalized input records to both sides, run `snapshot` and then selected-group `project`, and compare the ordered fixture-key vector, row kinds, group name/count, and full displayed row content. Java input normalization for null strings must be represented explicitly; Rust `String` fields cannot carry null.

## Baseline and gaps

The preserved source baseline is the Java helper at the pinned checkout above. The existing Java host test was already present at baseline but did not contain the added edge fixture; the modified test adds coverage, yet it is neither an immutable pre-migration oracle output nor a Rust differential. The Rust unit test currently covers the `ALBUMS` comparator only. No frozen shared JSON/expected-output files for these cases were found in the inspected player-test or Rust candidate paths.

The next D06 fixture receipt must carry the exact Java and Rust source revisions/hashes, fixture hash, input category/group/query, source order, stable fixture keys, expected Java output, candidate output, command lines, exit codes, and a per-case comparison. The JDK is unavailable in this environment, so this receipt is not produced here. Until then, tie ordering remains **NOT DIFFERENTIALLY VERIFIED**.
