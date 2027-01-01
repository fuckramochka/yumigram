# C01 raw artifact retention checklist

Preparation checklist for C01/C08/C10. No measurements were run.

- [ ] Retain original device trace/replay files for each run, not just summaries; keep the exact route, scenario and paired AB/BA run ID in the receipt.
- [ ] Retain raw per-iteration metric samples with units, variant, warmup/measured label, fixture identity, device identity and timestamp.
- [ ] Record SHA-256 and repository-relative path for each trace, raw sample file, fixture/manifest, oracle output and APK. Keep input, expected output and manifest hashes distinct.
- [ ] Record source commit/tree, toolchain/build profile and baseline/candidate APK SHA-256 beside every sample set; C10 scoring must bind to the same immutable identities.
- [ ] Preserve invalidated or excluded runs unchanged. Add exclusion reason, rule, reviewer and pair ID; retain them in planned/valid/invalid counts. Do not silently delete samples or decide exclusions after viewing the candidate result.
- [ ] Keep thermal/CPU/battery drift observations and any rerun linked to the invalidated run; current docs require retention but do not define numeric invalidation cutoffs.
- [ ] For C08, preserve Perfetto/simpleperf/trace artifacts, capture configuration and raw samples; distinguish kernel, bridge-inclusive and whole-app evidence.
- [ ] For C10, retain parity receipts and statistical decision inputs alongside the raw artifacts; never replace raw data with a single score.
- [ ] Store artifact paths in the repo report or approved evidence store and record immutable location/accession. Avoid real private content and redact account identifiers/secrets from logs while preserving opaque test aliases.

Retention duration, approved storage location and numeric exclusion cutoffs remain unresolved and must be agreed before collection. This checklist defines no new thresholds and does not claim C01/C08/C10 passed.
