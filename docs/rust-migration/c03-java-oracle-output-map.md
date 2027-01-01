# C03 Java oracle output map

**Status: proposal only.** The checked-in `c03-small.json` is deterministic synthetic input, not an expected result file. No Java oracle was run and no expected outputs or hashes are claimed here.

## Source of truth by domain

| C03 payload | Candidate Java reference | Required observation | Current limit |
|---|---|---|---|
| `/dialogs` | The relevant dialog projection/filter behavior identified by F01/F04 and `DialogsActivity` owners | Ordered projected row kinds and source IDs, route/filter state, enabled/click identity, and visibility where the chosen case exercises them | C03 records are projection-level data, not Telegram TL objects. A deterministic synthetic-to-Java adapter and exact exercised route must be frozen first. Do not treat generator fields or `expected_include` from the separate F02 corpus as Java output. |
| `/music` | `MusicLibraryFilter` via the Java runner in `Tools/player-tests` (D01/D02); D05 adds worker lifecycle observations | For each request: mode/category/filter input, ordered stable source-row IDs and relevant row fields; lifecycle output only when that case explicitly exercises it | Existing Java tests and the Rust index do not yet consume one frozen shared C03 projection corpus. The known tie fixture selects `ALL`, so it does not establish artist tie-sort output. |
| `/texts` | Java text/span owner behavior documented in F06, with `MessageObject` entity/span construction | Exact UTF-16 offsets, lengths, span classes/order, and relevant entity values after Java processing | C03 JSON entity records are not yet converted to Java message objects. F06's existing synthetic oracle cases are not an output corpus for C03. |

The selected Java reference must be named per profile. A single C03 file may contain three arrays, but an oracle output digest must identify exactly one selected domain and one frozen invocation. If a payload is used only as a timing workload, record `oracle.status = not_applicable` with a reason; do not invent an oracle output. For parity workloads, an absent Java run means the expected result stays absent and the gate remains blocked.

## Output files and hash separation

Use distinct immutable artifacts for:

1. **Input bundle** — exact bytes from the generator; `bundle_sha256` covers the complete JSON file.
2. **Selected input** — profile ID, JSON Pointer, and an optional canonical selected-payload digest. This is separate from the full bundle digest; specify canonicalization before hashing.
3. **Java oracle output** — output captured from the named Java implementation, with source/test revision, toolchain/JDK, exact command and exit code. Hash exact output bytes as `oracle_output_sha256`.
4. **Run receipt** — C01/C06/C10 device/APK, order, samples, invalidation and metric fields; it references the profile, bundle digest and, for correctness-bound runs, the oracle output digest. Never include run-specific fields in the immutable input or oracle artifact hashes.

Do not reuse one field named only `fixture_digest` for these objects. The input digest, selected-payload digest, expected-output digest and device trace digest mean different things. Failed or unavailable Java execution records `BLOCKED` or `NOT RUN`, a reason and the attempted command if applicable; it produces no expected-output hash.

## Proposed output shape (not populated)

```json
{
  "oracle_schema": 1,
  "profile_id": "c03-music-v1-n128",
  "input": {
    "bundle_path": "Tools/rust-migration/fixtures/c03-small.json",
    "bundle_sha256": "<exact bundle bytes>",
    "domain_pointer": "/music",
    "selected_payload_sha256": "<only after canonicalization is frozen>"
  },
  "reference": {
    "implementation": "MusicLibraryFilter",
    "source_revision": "<exact source/test tree identity>",
    "jdk": "<exact version>",
    "command": "<exact argv>",
    "exit_code": null
  },
  "status": "not_run",
  "output_path": null,
  "oracle_output_sha256": null
}
```

The example is a schema sketch. `null` means the artifact has not been captured. It must not be accepted as a pass or as a stable result.

## Required capture sequence before any C03 parity claim

1. Freeze profile ID, domain pointer, seed, count, generator source hash, interpreter version, exact command and exact input bundle bytes.
2. Define the Java adapter from that domain's simple C03 JSON records to the production-facing objects. Record adapter source and its tests separately from the oracle output.
3. Run the named Java reference on the exact selected input and capture output bytes without copying expected values from generator logic, comments, or a Rust implementation.
4. Re-run the Java reference on unchanged input and establish whether output is byte-stable. If ordering is intentionally nondeterministic, define the Java-owned canonical semantic projection before hashing; retain raw output too.
5. Bind a future Rust comparison to the same input digest and compare canonical outputs under the frozen schema. Record command/exit/result per case and never replace Java output with candidate output.
6. For proposed larger dialog and music profiles, repeat the complete mapping separately. The `--count` generator creates equal counts for all domains; the dialog and music profile pointers must refer to exact bundles whose full-bundle hashes are recorded.

Until these steps produce real artifacts, C03 supports only deterministic synthetic-input inventory. It does not close D02/D05 parity or C04/C06/C10 performance gates.
