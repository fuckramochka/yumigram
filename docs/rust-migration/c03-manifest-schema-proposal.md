# C03 — immutable corpus manifest schema proposal

**Status: proposal only.** This schema works with the current `generate_c03.py` CLI, which emits one JSON bundle containing equal `dialogs`, `music`, and `texts` counts. No assets were generated and no hashes are invented here.

## Compatibility rule

Generate one bundle per requested count using the current `--seed`, `--count`, and `--output` options. A domain profile selects one top-level array with a JSON Pointer. For example, a dialog profile of 1,000 records points to `/dialogs` inside the 1,000-count bundle. The bundle also contains 1,000 music and text rows, but those are irrelevant to that profile. Distinct dialog and music sizes therefore point to different bundle outputs; do not imply the current generator can set per-domain counts in one run.

Keep generated bundle bytes as the immutable C03 artifact and bind the profile to its domain pointer. If a future generator adds per-domain count arguments or emits domain-only files, increment the manifest schema or generator revision and freeze a new artifact; do not reinterpret existing manifests.

## Manifest shape

```json
{
  "manifest_schema": 1,
  "suite": "yumigram-rust-c03",
  "generator": {
    "path": "Tools/rust-migration/fixtures/generate_c03.py",
    "source_sha256": "<sha256 of exact generator bytes>",
    "python_version": "<exact interpreter version>",
    "serialization": "json ensure_ascii=false indent=2 utf-8 final newline"
  },
  "profiles": [
    {
      "profile_id": "c03-dialogs-v1-n1000",
      "profile_schema": 1,
      "domain": "dialogs",
      "seed": 1498762569,
      "count": 1000,
      "generator_args": ["--seed", "0x59554d49", "--count", "1000"],
      "bundle_path": "Tools/rust-migration/fixtures/profiles/c03-bundle-v1-seed59554d49-n1000.json",
      "bundle_sha256": null,
      "domain_pointer": "/dialogs",
      "selected_record_count": 1000,
      "selected_id_first": 1099511627777,
      "selected_id_last": 1099511628776,
      "oracle": {
        "status": "not_run",
        "implementation_revision": null,
        "command": null,
        "output_path": null,
        "output_sha256": null
      }
    }
  ]
}
```

In this proposal, `bundle_sha256: null` is an explicit ungenerated state, not a wildcard. Do not accept a profile for benchmarking until the bundle exists and the digest is a lowercase 64-hex SHA-256. IDs above are examples of naming/identity structure, and numeric record ID endpoints follow the current generator's `2^40 + i + 1` dialog convention; validate against actual bytes before freezing.

## Required invariants

- `profile_id` is stable and unique; encode schema, domain, seed, and selected count. Any change to generator bytes, serialization, seed, domain selector, or count gets a new ID/artifact.
- `domain` is exactly one of `dialogs`, `music`, or `texts`; `domain_pointer` is the matching top-level pointer (`/dialogs`, `/music`, or `/texts`).
- `count` equals the generator's global `--count`, and `selected_record_count` equals the array length found at `domain_pointer`. This is the explicit constraint imposed by the current generator.
- `generator_args` preserves the exact invocation in argument order. Seed is stored both as an integer and in the command form so it can be reproduced without ambiguity.
- `bundle_path` is repository-relative, versioned, and never overwritten after freeze. `bundle_sha256` covers the full JSON bundle bytes, not just the selected array. If selected-array bytes are separately canonicalized for a consumer, add a distinct `selected_payload_sha256` and define canonicalization; never substitute it for the bundle hash.
- `selected_id_first` and `selected_id_last` are convenience checks, not identity. The exact bundle SHA is authoritative.
- Oracle output is an independent artifact and must name its Java implementation revision and exact command. `status` remains `not_run` and hashes null until it is actually captured and reviewed. Input bundle hash and oracle output hash must remain separate.
- Run-specific device/APK, AB/BA order, samples, variance, invalidations, and thermal conditions belong in C01/C10 run receipts, not this immutable manifest. Those receipts reference `profile_id`, `bundle_sha256`, and (for correctness-bound runs) `oracle.output_sha256`.

## Proposed freeze process

1. For each size, choose one domain profile and exact `--seed`, `--count`, and output path. Retain the untouched `c03-small.json` as the small development fixture.
2. Generate the bundle only after the profile is approved, fill the source/interpreter metadata, and compute the bundle SHA-256.
3. Repeat the same command to a temporary path and confirm byte equality before marking the bundle frozen. Preserve both command receipts.
4. Run the selected Java oracle separately, recording its revision, command, output path, and output digest. Until this exists, the profile is deterministic input only and not a correctness oracle.
5. Reference the frozen profile and exact hashes from every paired baseline/candidate sample set.

This proposal adds no assets and does not claim any current benchmark profile is frozen.
