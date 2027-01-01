# D02 — differential preparation

**Disposition: NOT READY for Java/Rust differential.** This is a repair scope
proposal only; it does not alter the shared Java test, run Java, or claim
parity.

## Preserve the Java reference

Use one explicitly accepted base revision as the reference identity. Before
creating or editing oracle fixtures, record:

- the accepted Git commit and tree identity;
- SHA-256 of `TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryFilter.java`
  and any other Java source that defines the compared behavior;
- SHA-256 of the runner and the fixture input set;
- JDK vendor/version and the exact command used to generate expected output.

Keep the reference implementation immutable after those values are recorded.
Treat the modified `Tools/player-tests/MusicLibraryFilterTest.java` as a
working-tree test edit, not as the historical oracle itself. It currently
compiles the checked-out Java helper and asserts hand-written outcomes; it
does not serialize a reusable expected-output corpus for Rust. Do not derive
the reference by copying Rust results or by changing the Java behavior to fit
the candidate.

For each fixture, freeze both inputs and the ordered Java output. A compact
line-oriented format can hold input track identity, nullable title/author/
album, category, group, query and downloaded predicate result, followed by
ordered rows containing either the source identity and visible fields or a
group header and count. Keep source identity separate from duplicate numeric
track IDs. Include an explicit format version and content hash. The runner
should emit deterministic records without host timing; performance output
does not belong in the parity corpus.

Once JDK 17 is available, run the Java reference from the recorded source
snapshot, save the full command and exit code, and store the generated output
and hashes with the fixture manifest. Then have the isolated Rust candidate
consume the exact same inputs and compare ordered records byte-for-byte (or
through a documented canonical encoding). A Rust pass must not replace the
Java-generated expected data.

## Tie-sort fixture repair

The current test creates `tieZ` then `tieA` with the same author, but calls
`snapshot(..., all)`. In that category the helper does not sort by artist, so
the assertion only observes source order.

The minimum correction is to select `MusicLibraryFilter.ARTISTS` for this
fixture and keep the source list `[tieZ, tieA]`. Both author keys remain equal;
the expected output should retain `tieZ` before `tieA`, which exercises stable
equal-key ordering. Add a separate non-equal artist case with reverse-sorted
input if the fixture also needs to prove that the category performs sorting.
These are proposed edits only; the test file was not changed.

## Acceptance boundary

The correction and frozen Java corpus are still pending. The earlier runner
attempt stopped with exit 127 because `java` was unavailable. Until a
successful JDK 17 receipt exists, fixture generation and differential results
remain unverified. This proposal does not imply that the helper-level Java
tests cover Android dialog rendering, lifecycle, or account switching.
