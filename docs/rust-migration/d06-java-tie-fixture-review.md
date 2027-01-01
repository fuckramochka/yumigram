# D06 tie fixture source review

Source-only check of the equal-sort-key case across the Java helper, its host fixture, and the isolated Rust candidate. No tests or builds were run.

- `Tools/player-tests/MusicLibraryFilterTest.java` defines `all = MusicLibraryFilter.ALL` and `albums = MusicLibraryFilter.ALBUMS`. Its purported artist tie case passes `all` to `MusicLibraryFilter.snapshot(List.of(tieZ, tieA), all, ...)`. With `ALL`, the production helper does not execute either `ARTISTS` or `ALBUMS` comparator, so the assertion only checks that an un-sorted input list remains in source order. Its description overstates what the fixture exercises.
- The Java helper at `TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryFilter.java` sorts authors only for `ARTISTS`, and albums only for `ALBUMS`, using Java's stable `List.sort` with `String.CASE_INSENSITIVE_ORDER`.
- `TMessagesProj/jni/yumi-core/src/music_index.rs` has an equal-key test, but invokes `snapshot(src, ALBUMS)` with equal album values. It checks source order for the album comparator and keeps repeated `value` entries distinct. It does not test the artist comparator.
- Neither current fixture compares the same artist-sort inputs and expected ordered identities across Java and Rust. Consequently there is no cross-language proof for stable author ties, comparator parity, or identity preservation in that branch.

Status: **PARTIAL / NOT DIFFERENTIALLY VERIFIED**. A useful future differential case would feed an unsorted pair with equal authors through the Java `ARTISTS` category and Rust `ARTISTS` category, then compare ordered unique source identities and the complete projected rows. This note records the needed case; it does not alter either fixture.
