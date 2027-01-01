# C04 — receipt fields missing from the source crosswalk

**C04 remains NOT RUN / NOT SATISFIED.** Compared `c04-trace-source-crosswalk.md` with C01's run-manifest requirements and C08's trace receipt. This review records only fields absent or not explicit in the C04 receipt; it does not describe a capture or provide measurements.

## Add to a future C04 run manifest

- **Toolchain/build provenance:** compiler and Android build-tool pins; benchmark/test APK identity and signing relationship to the installed product APK. The crosswalk has commit, APK hash, variant and ABI, but not these provenance fields.
- **Fixture reproducibility:** generator name/version or source revision, fixture generator SHA, and per-scenario counts/distribution. Seed and manifest hash alone do not bind generator behavior.
- **Paired conditions:** explicit baseline/candidate AB/BA ordering, network state, and cache state per iteration. The current scenario row mentions playback/cache state but has no network field or paired-order receipt.
- **Statistical decision record:** planned valid paired count, invalidated raw samples and reasons, predeclared outlier/noise rule, confidence interval or spread method, units, and named pass/regression thresholds. The current receipt asks for sample counts, summary statistics and iteration order but does not freeze these choices before observations.
- **Trace signals:** RenderThread slices, CPU scheduling/frequency, memory/GC samples, frame deadline misses and the method/version used to derive them. The crosswalk lists frame timeline, jank, CPU/memory “where captured,” but does not require these C08 signals or their capture source explicitly.
- **Reviewer provenance:** reviewer identity and review result/signoff tied to raw trace hashes. A date is listed, but reviewer result is not.

These common fields should be filled with `UNRESOLVED` or `NOT CAPTURED` until a protocol owner freezes or records them; they must not be inferred after seeing a run. C08's Profile-specific gesture replay cases remain out of C04's route scope, though the shared trace provenance and signal fields apply.
