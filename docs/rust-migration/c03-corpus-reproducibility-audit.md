# C03 — Corpus reproducibility audit

**Disposition: seeded fixture present; Java oracle mapping incomplete.** This is a source/manifest inspection only. No corpus regeneration or tests were run.

## Confirmed in the current tree

- `Tools/rust-migration/fixtures/generate_c03.py` defines default seed `0x59554D49` (decimal `1498762569`) and count 128. Its local `random.Random(seed)` drives dialog unread/date and music duration fields; other generated fields are functions of the index. It writes UTF-8 JSON with stable key insertion order, indentation, and a final newline.
- `c03-small.json` declares schema 1, that seed, count 128, and synthetic-only notice. It has 128 dialog, 128 music, and 128 text records, with invented IDs/content. The README describes multilingual, emoji, bidi, and multiline examples and documents CLI overrides.
- Current checked-in fixture bytes: 69,718 bytes; SHA-256 `71362346caf1100ce03cf66bb89a145bd97aeace9e156fecb49380d53c717d99`. This identifies the inspected file; by itself it does not prove a regenerated match.
- The README explicitly says fixture expected projections must be compared with the Java oracle, not assumed from generator intent.

## Missing before C03 can support performance or parity gates

- No mapping ties each generated record to a concrete Java oracle invocation, output, and expected result. Dialog/music/text cases are generated data, not validated projections.
- The checked-in default is 128 per domain. Masterplan performance workloads call for 100/1k/10k dialogs and 1k/10k/50k tracks; the generator accepts a count override, but there are no frozen manifests/digests here for those workload sizes.
- No receipt in these files records two independent regenerations and matching output hashes. The source structure is deterministic for equal inputs and Python behavior, but the checked-in file has only the digest above in this audit.
- No Android benchmark receipt connects this fixture to C04/C05 measurements; device execution is a separate gate.

## Next step

Freeze fixture IDs, seed, count, manifest digest, and Java invocation/result mapping for the exact workload before using it as an oracle or timing input. Keep `c03-small.json` as a small synthetic fixture; produce and separately identify larger outputs only when a specific benchmark requires them.
