# D03 Java baseline capture plan

**State: PROPOSAL / NOT CAPTURED.** The host runner's last recorded attempt
stopped with exit 127 because `java` was unavailable. The checked-out Java test
is modified and contains helper checks, not a preserved pre-change corpus. No
Java output or Rust comparison is claimed here.

## Pin the reference first

For each capture, record the commit and dirty-file hashes for `MusicLibraryFilter.java`,
`MusicLibraryTest.java`, and `run-library.sh`; the JDK vendor/version and exact
command; the fixture manifest hash; and the stdout/stderr/exit status. Preserve a
baseline Java source/test pair separately from any candidate pair. Do not treat
the present modified test as the old implementation's expected-output corpus.

## One case input

Represent each case as canonical UTF-8 JSON with stable key ordering. Keep
`null` distinct from `""`; preserve Java UTF-16 strings and source order. Use a
unique fixture key per source occurrence even when track IDs duplicate.

```json
{
  "case_id": "D03-...",
  "owner": {"account_slot": 0, "user_id": "synthetic-alias", "controller_epoch": 1},
  "list": {"key": "all|albums|downloads|list/name", "load_token": 1},
  "filter": {"revision": 1, "category": "all", "group": null,
              "query_raw": "", "query_java_normalized": ""},
  "tracks": [
    {"source_key": "src-0", "id": 1, "title": "...", "author": null,
     "album": "...", "downloaded": true}
  ],
  "events": [{"seq": 1, "kind": "submit"}]
}
```

The fixture must copy only values read by the Java filter: ordered source
occurrence, category/list mapping, nullable **source** display metadata and the
exact downloaded predicate. Keep those input values distinct from the Java
snapshot captured by the oracle: `MusicLibraryFilter.snapshot` converts null
title/author to `""`, and reads/converts album to `""` only for Albums; outside
Albums its captured album is `""` without reading the accessor. Therefore each
`snapshot` event and snapshot hash must contain these post-capture values, not
the raw fixture values. Preserve raw fixture bytes/hash separately so a Rust
candidate is given the same source input and its adapter's normalization can be
compared. It must not serialize `MessageObject`, preferences, controllers,
Android objects or real account identifiers. Record both raw and normalized
query where Java normalization is part of the case. Hash both in the
case/request input: Java `project` computes `query_raw.trim().toLowerCase(Locale.ROOT)`.
`String.trim()` removes leading/trailing UTF-16 code units `<= U+0020`; it is
not the broader Unicode whitespace trim used by some candidate runtimes. C03's
`/music` records have no query or group fields, so an oracle case derived from
C03 must bind its explicit request supplement (including raw and Java-normalized
query) into the selected-case hash; the bundle hash alone does not bind it.

## Capture events in order

Each event has a monotonic `seq` and a case-local request ID. Cover:

1. `submit` with the full immutable input and its SHA-256.
2. `snapshot` with ordered entries (source key, copied strings, search index,
   category) before projection.
3. `project` with query/category/group and the exact downloaded-state inputs.
4. `complete` with ordered output, content hash, elapsed time and status.
5. For lifecycle cases: `replace_list`, `replace_filter`, `stop`, `restart`,
   `account_reuse`, `callback_ready`, and `apply_or_reject`; include each token
   and the deterministic accept/reject reason.

The Java producer is the only authority for expected rows. Capture expected
outputs from a pinned Java implementation, then store those output bytes and
hashes read-only. Rust must consume the same input bytes and compare the same
canonical output bytes. Do not re-run the candidate and overwrite expected
output files.

## Output fields

For every projected row, serialize `row_kind`, `source_key`, source index,
category, nullable group name, group count, display title/author/album,
downloaded state and enabled state. Include list ordering, synthetic/header
rows, duplicates, empty groups and click/source identity where applicable. A
separate event result records whether a callback was applied or rejected and
why. Hash input, snapshot and final output independently; a single ambiguous
fixture digest is insufficient.

Include at least these case families: source-order playlist/all; sorted Artists
and Albums with equal-key stable ties; Downloads; null/empty and Unicode
metadata/query; duplicate track IDs with different source keys; empty groups;
query/group replacement; list replacement; stop/restart; account/user reuse;
and callback arrival out of order. For tie coverage, use the actual sorted
category (`ARTISTS` or `ALBUMS`); the current test's `ALL` case does not exercise
artist sorting.

## Receipt and current blockers

Receipt fields: baseline/candidate source hashes, fixture input/hash, Java and
Rust commands + exit codes, toolchain identity, per-case ordered output hashes,
event timeline, applied/rejected result, and a byte-for-byte comparison result.
Keep timing as a separate host observation; it is not a parity result.

Still missing: JDK 17, a successful runner receipt, a preserved independent
Java reference output corpus, the corrected sorted-category tie case, immutable
fixture/output files, and a same-input Rust differential run. D02 and D03 remain
unverified until these receipts exist.
