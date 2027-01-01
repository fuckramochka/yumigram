# D02 — runner and fixture crosswalk

**Status: PARTIAL / NOT EXECUTED.** This is a static inventory of the host
runner and current fixture source. It is not a Java pass receipt or an
independent pre-change reference.

## Runner boundary

From repository root, the intended command is:

```sh
bash Tools/player-tests/run-library.sh
```

The script makes a temporary output directory, compiles
`MusicLibraryFilter.java` together with `MusicLibraryFilterTest.java` using
`java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17`, runs
`org.telegram.ui.music.MusicLibraryFilterTest`, then invokes
`PlayerJavacParse.java` on `MusicLibraryDialog.java`. It cleans the temporary
directory on exit. It does not compile the Android app, execute the Android
dialog, or validate UI rendering, lifecycle on Android, JNI, or a Rust
candidate.

The earlier recorded attempt failed at the first invocation with exit 127
(`java: command not found`). Neither the filter fixture nor the parser pass
has an execution receipt from that attempt. JDK 17 with the compiler module
must be available before this command can produce a result.

## Fixture coverage in the current working tree

`MusicLibraryFilterTest.main` contains checks for category routing, playlist
source order, album group ordering, combined group/query filtering, downloaded
state, null metadata normalization, a small Unicode case-insensitive search,
empty artist groups, duplicate source IDs, category reset, synthetic request
generation acceptance, same-ID row content changes, metadata-read counts, and
a host-only projection timing loop. This is helper-level behavior. Most cases
exercise the checked-out `MusicLibraryFilter` implementation directly.

The `tied` case is labeled as a stable artist sort check but snapshots with
the `all` category. That path does not sort by artist; its assertions establish
source order only. It does not establish equal-key sorting parity. The
test also contains no serialized expected-output corpus or digest that can be
consumed independently by Rust. Unicode coverage is representative, not a
complete Java/Rust Unicode comparator contract. There are no Java-derived
fixtures for malformed inputs beyond null metadata, nor an executed reference
for every category, ordering, and group edge case in the D02 backlog.

## Missing D02 evidence

- A successful JDK 17 runner output and exit status for the exact candidate
  tree.
- A corrected equal-key sorting fixture that actually selects the sorted
  category, plus frozen expected ordered row/group outputs.
- A versioned, reusable Java reference corpus and fixture identity/hash that
  the Rust candidate can consume in a differential comparison.
- Broader malformed/empty metadata, sorting tie, category, grouping, and
  Unicode edge cases with explicit expected outputs.
- Rust-versus-Java equality evidence. The current host test alone cannot
  establish this comparison.

No tests, builds, or device actions were run for this crosswalk.
