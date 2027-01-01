# D06 — music index parity gaps

Status: **isolated candidate; Java differential parity NOT VERIFIED**. This is a source comparison, not a test result. D06 requires exact sorted IDs/groups, batch API, bounded input, and property tests; the masterplan also requires row kinds, empty state, group order, stable ordering, cover decisions, and exact clicks to match before integration.

## Candidate behavior in `yumi-core/src/music_index.rs`

- `snapshot` owns the supplied track records, clears album text outside Albums, and sorts Artists/Albums by a locale-independent lowercase key. Rust's stable `sort_by` preserves input order on equal keys.
- `project` trims/lowercases the query and performs substring search on title + author, adding album only in Albums. Artists/Albums without a group emit first-seen group headers and counts; selecting one exact, case-sensitive group emits songs. Downloads uses the stored `downloaded` flag.
- Playlist routing recognizes `list/`, maps it to All, and returns no selected tab. The candidate carries a generic `value` but defines no production row identity, click, artwork/cover decision, or Android callback behavior.
- The API currently has no explicit input/query/output bounds or error result. Group counts use `usize`; Java uses `int`. Metadata fields are non-null Rust `String`s, so null normalization is outside this API.

## Java reference differences / uncertainty

`MusicLibraryFilter.snapshot/project` normalizes null metadata with `Objects.toString(..., "")`, precomputes a Locale.ROOT lowercase search index, sorts with `String.CASE_INSENSITIVE_ORDER`, and records `downloaded` via the supplied predicate in every song row. Its rows retain the original song object; UI diff identity and click/queue semantics are owned elsewhere. D01 records song diff identity as `(account, id, dialogId)`, group identity as group name, and content comparison also includes reference identity and displayed metadata.

The current modified `MusicLibraryFilterTest.java` has substantially broader Java-only coverage than the earlier D01 inventory: playlist reset/order, album grouping/filter, downloads, null metadata, one accented Unicode query, category-specific album search, empty artist grouping, duplicate IDs, load-generation lifecycle, same-ID wrapper/content updates, one-time metadata reads, scan counts, and a host-only projection timing loop. These fixtures are not wired to the Rust candidate and the Java test has not been run here. One test comment overstates its assertion: `tied` is built with category `all`, so it does not exercise sorting or prove stable equal-key artist ordering. The Rust candidate's tie test does sort Albums with equal keys, but there is no matching shared Java/Rust fixture; neither test covers equal-key artist sorting.

The Rust lowercase comparator is explicitly an approximation of Java's case-insensitive comparator. No shared oracle establishes matching Unicode behavior (including dotted I, Є/Ґ, ß, surrogate pairs, or combining marks), so ordering equivalence is unknown. Rust and Java candidate row structures also do not by themselves establish empty/loading UI states, cover decisions, stable IDs, exact click target, or account-scoped identity. `Tools/player-tests/MusicLibraryFilterTest.java` has representative fixtures, but its presence is not an executed differential result.

## Differential cases still required

1. Freeze one shared input corpus and compare Java/Rust ordered song identities, row kinds, group names/counts, and empty results for all categories, selected/unselected groups, playlist reset, and Downloads.
2. Cover stable ties in both Artists and Albums, duplicate IDs/references, duplicate metadata, empty strings, null Java metadata normalization, missing/empty groups, query whitespace, title/author/album inclusion rules, and download predicate changes. Correct or replace the current Java `all`-category tie fixture before using it as proof of stable sort behavior.
3. Pin Unicode lowercasing and sort behavior for ASCII case, dotted/dotless I, Є/Ґ, ß, supplementary characters/surrogate pairs, and combining marks. If exact Java order is not reproduced, keep Java collation as owner and compare/sort using Java-produced keys.
4. Compare row identity/content and click-to-song/queue mapping using the real Java owner; cover replacement objects with equal IDs, account/dialog ID collisions, and cover/content updates. Rust must return only bounded indices/keys, not take ownership of Android objects.
5. Add declared maximum input/query/output sizes and test at, below, and above each boundary with typed errors and no panic. Add property cases for permutation/tie stability, group count conservation, and filter membership.

## Gate

Do not connect this candidate through D07 until D02's Java oracle is runnable, D06 differential/property coverage passes on the same corpus, A06/B05 establish the actual bounded batch ABI/handshake, and C07 measures the full bridge path. No runtime, bridge, device, or performance claim is made here.
