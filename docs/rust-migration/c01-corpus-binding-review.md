# C01 ↔ C03 corpus binding review

**Disposition: fields are described, but no benchmark profile is frozen or bound to a run.** This was a document cross-check only; no corpus, oracle output, or measurement was generated.

## Present coverage

- C01 `PERFORMANCE.md` names dialog/music workload sizes and asks for seed, dataset size, fixture identity, raw samples, warmup, planned/valid/invalid counts, AB/BA order, and variance or confidence interval.
- The C01 audit calls for fixture generator/version and content digest in the immutable run manifest, but does not enumerate exact manifest field names.
- C03 proposes profile IDs, domain, schema, seed, count, generator-source hash, Python version, exact command, output SHA-256, byte length, ID range, and separately hashed Java oracle output.
- C10's scoreboard currently uses the generic `fixture_id_seed_size / parity_fixture_digest` field and has separate repeats/raw-samples fields.

## Missing binding metadata

1. **No frozen identity exists yet.** C03 profile IDs are proposals only; generated profile bytes and hashes are explicitly absent. The current 128-per-domain small fixture has an inspected digest, but the docs do not establish two regeneration receipts or a Java oracle digest.
2. **C01/C10 do not require the full C03 manifest by reference.** A receipt should include the exact C03 `profile_id`, `schema`, `domain`, `count`, `seed`, generator source SHA, Python version, command, input byte length and input SHA-256. For any correctness-bound timing, it should also carry the Java oracle revision/command and oracle output SHA-256. Profile names or nominal counts alone do not identify the bytes.
3. **The corpus/output distinction is underspecified.** C03 calls out input and oracle output hashes; C10's `parity_fixture_digest` does not say whether it is the input digest, expected-output digest, or a combined manifest digest. Keep named fields for each, optionally add a manifest SHA that covers both.
4. **Per-domain sizes need a selected profile.** The current generator applies one `--count` to dialogs, music, and text. C01's dialog and music workload sizes differ, so the run manifest must identify domain-specific profile IDs/counts rather than imply one count covers all arrays.
5. **Sample policy is not part of the corpus manifest.** C01 has sample/warmup/invalidations/AB-BA/noise fields and C10 has receipt slots, but no field explicitly binds each raw sample file to the corpus profile ID and input hash. Add those values to every sample-set receipt, preserve raw sample hashes and invalidated runs, and record planned versus valid counts plus the predeclared confidence/noise decision. Do not store mutable run-specific sample counts in the immutable corpus manifest.

## Suggested minimal receipt binding

For each baseline/candidate scenario row, use named fields:

```text
corpus_profile_id / schema / domain / count / seed:
generator_source_sha256 / python_version / command:
corpus_bytes / input_sha256 / manifest_sha256:
oracle_revision / invocation / expected_output_sha256:
sample_set_id / raw_samples_path / raw_samples_sha256:
warmup_planned / repetitions_planned / valid_count / invalidated_count_and_reasons:
AB_BA_order / variance_method / confidence_interval / predeclared_noise_rule:
```

Keep corpus and sample-set identities separate: the corpus manifest is immutable input provenance, while the receipt is one execution's device, APK, thermal, ordering, and statistical record. Every paired baseline/candidate sample set must reference the same corpus profile and exact input hash.

## Gate status

C03 profile generation and Java oracle comparison remain unperformed; C01's AB/BA measurement policy is guidance rather than run evidence; C10 remains `NOT SCORED`. These documents define the missing metadata but do not supply frozen outputs or measured receipts.
