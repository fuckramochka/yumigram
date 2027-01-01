# J08 — integrated candidate gate (evidence receipt)

**Current verdict: NOT RUN / NOT PASSED.** This is a gate checklist, not an acceptance result. Backlog J08 requires exact artifact evidence and applicable results from H08, G08 and B09. The current checkout has planning/source audits only for these gates; there is no exact candidate APK or physical-device receipt.

## Gate inputs and present evidence

| Dependency | Required evidence | Present evidence | Status |
|---|---|---|---|
| H08 settings/plugin/updater | Supported backup, plugin and updater flows pass against synthetic state; existing data preserved; test variant/device receipt and logs | H03 is only a validator boundary audit; H05 synthetic source-level checker passed, but DEX/JVM compatibility is unverified; H06 updater source/oracle inventory only. No integrated build or Android receipt. | NOT SATISFIED |
| G08 media soak | 30–60 minute voice/round/music run, errors/reconnects and memory samples on physical device, exact APK and fixture IDs | G01 source ownership audit, G02 synthetic WAV/PPM corpus, G03 isolated model tests and G05 stress plan exist. No Android media soak, codec/network/device run or memory receipt. | NOT SATISFIED |
| B09 exact APK reproducibility | Exact package, certificate, version, ABI and SHA verified against reproducible CI artifact; ELF/native checks for supported ABI/flavors | B04 says CI #315 build/upload succeeded but APK cannot be retrieved; reported SHA cannot be recomputed. B07 lacks matched APK/ELF/symbol evidence. No B09 verifier result. | NOT SATISFIED |

## Required receipt before any pass

Record one candidate identity and link every result to it:

- source commit and tree; recursive submodule SHAs; Cargo.lock and pinned toolchain;
- immutable APK/AAB provenance, byte size and SHA-256; package/version/flavor; signer certificate digest; ABI list;
- exact supported ABI/flavor matrix and ELF/build IDs/alignment checks;
- H08 command, test names, synthetic fixture revisions, outputs and data-preservation checks;
- G08 device model/build fingerprint/API/ABI, test-account fixture identifier (synthetic only), duration, player routes, network transitions, memory samples, failures and log artifact;
- B09 verifier command/output and a reproducibility comparison against the same input identity;
- unresolved failures, skipped cases and owner disposition. Missing values stay `NOT RUN`.

## Stop conditions

Do not mark J08 passed if APK identity/certificate is inferred from documentation rather than inspected bytes, if any supported ABI/flavor is omitted, if H08 or G08 lacks its own required execution evidence, or if the APK differs between checks. A successful compile, source-level test, fixture parse, or CI control-plane “upload succeeded” message is insufficient by itself.

## Current blockers and next actions

1. Retrieve the original CI #315 APK (or owner-provided immutable object with provenance); recompute its SHA-256 before inspection. See `artifact-baseline.md`.
2. Produce and verify the actual candidate APK and B09 package/certificate/ABI/ELF report.
3. Run H08 on the exact candidate with synthetic-only settings, plugin and updater fixtures.
4. Run G08 on a physical device with the same APK and retain full soak and memory receipts.
5. Re-run this checklist against those exact artifacts and issue a verdict. Until then J08 remains NOT RUN.
