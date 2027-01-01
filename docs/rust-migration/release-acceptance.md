# J09 — release acceptance review (evidence scaffold)

**Verdict: NOT RUN / NOT PASSED.** This document is a release-review scaffold, not an approval or a claim that the migration is complete. Backlog J09 depends on I09, E10, H10 and J08. Fill this review only from retained evidence tied to the exact candidate artifact below. Missing, inferred, or source-only evidence stays `NOT VERIFIED`.

## Candidate identity (one immutable artifact for the whole review)

| Field | Required evidence / value |
|---|---|
| Source commit and tree | `NOT RECORDED` — `git rev-parse HEAD`, `git rev-parse HEAD^{tree}` |
| Recursive submodule SHAs | `NOT RECORDED` — `git submodule status --recursive` |
| Cargo.lock and toolchain | `NOT RECORDED` — exact lockfile digest and pinned Rust/SDK/NDK/AGP/JDK/CMake/Gradle versions |
| Build workflow/run/job | `NOT RECORDED` — immutable run URL/ID and successful artifact-producing job |
| APK artifact provenance | `NOT AVAILABLE` — immutable artifact URL/object, retrieval time, and custodian |
| APK filename, byte size, SHA-256 | `NOT AVAILABLE` — recompute from retrieved bytes; do not copy a reported digest as proof |
| Package, version code/name, variant | `NOT VERIFIED` — inspect the APK manifest and record exact output |
| Signer certificate SHA-256 and schemes | `NOT VERIFIED` — `apksigner verify --verbose --print-certs`; never record signing secrets |
| ABI and packaged native inventory | `NOT VERIFIED` — enumerate actual APK entries and every packaged `.so` |
| Candidate identity token | `NOT SET` — use the APK SHA-256 in every gate receipt and device record |

Do not combine results from different APK hashes. A replacement build starts a new review identity and requires rerunning every artifact-dependent gate. Keep APK bytes in controlled evidence storage; link the immutable object rather than committing it here.

## Gate matrix

These are the Masterplan §18 gates. Record a result only after linking command output, report, or device receipt. `PASS` requires the specified proof; `PARTIAL` or `NOT VERIFIED` blocks release acceptance.

| Gate | Required proof and concrete artifact/device receipt | Current evidence / disposition |
|---|---|---|
| **G0 — source, dependencies, identity, reproducibility, parity inventory** | Exact source commit/tree, recursive gitlink SHAs, lockfiles and toolchain; candidate APK provenance and reproducible-build comparison; approved baseline identity; complete feature parity register with verified/unverified rows and owners. Receipt must name the candidate SHA-256. | **NOT VERIFIED.** Historical T32 values in the plan are not current APK bytes. B04 says the CI #315 APK is unavailable and its digest cannot be recomputed. A02 parity inventory is backlog work. |
| **G1 — Rust / FFI integrity** | Pinned-toolchain `cargo fmt --check`, `cargo test --locked`, `cargo clippy --locked --all-targets -- -D warnings` (with justified target exceptions), JNI/ABI compatibility output, bounds/lifetime/ownership review, and review of all new `unsafe`; preserve logs and exact source SHA. | **NOT VERIFIED.** No consolidated candidate-bound Rust/FFI gate receipt is recorded here. |
| **G2 — differential correctness and regression protection** | Differential golden tests plus applicable randomized/property/fuzz and negative-input results; list exact suites, fixture revisions, commands, exit codes, and source SHA. Show existing tests were not removed or weakened. | **NOT VERIFIED.** J04 is inventory only and reports no consolidated current-run receipt. Source or fixture presence is not a pass. |
| **G3 — Android build, native link, descriptors, ABI/flavors** | Full release-like Gradle build and native link; inspect actual compiled descriptors; confirm the exact supported flavor/ABI matrix from real outputs; inspect every packaged ELF and APK alignment. Attach build logs, APK SHA, tool versions, ABI inventory, build IDs, and 16 KB checks. | **NOT VERIFIED.** B08 is source/build audit only; no candidate APK, complete packaged-ELF report, or 16 KB runtime receipt. Do not infer supported ABIs from helper scripts. |
| **G4 — Android user-flow instrumentation** | On the exact candidate APK, retain instrumentation/smoke receipts for startup, synthetic test-account login, chats, media/voice/round video, search, Yumior, Profile V2, settings and supported plugin flows. Each receipt names device/API/build fingerprint, test names, fixture ID, APK SHA, result and logs. | **NOT VERIFIED.** J03 documents matrix preparation, not executed Android runs. Emulator results do not replace physical-device reliability evidence. |
| **G5 — visual, touch and accessibility parity** | Candidate-bound visual/touch/accessibility comparison for supported themes, locales including RTL, large font, orientation, TalkBack and actual reduced-motion setting; include before/after captures or structured output, device/configuration, test IDs and reviewer disposition. Include Yumior/Profile gesture replay and layout/hit-target findings. | **NOT VERIFIED.** E10 is a dependency with no final visual report identified in the current scaffold. Existing acceptance specs are not execution receipts. |
| **G6 — physical-device A/B and regression policy** | Baseline and candidate A/B on the same named physical device, Android build, refresh rate, thermal/battery/network conditions, release-like mode and seeded dataset. Retain raw trace/summary, repetitions, variance/noise, PSS/GC/jank and selected target latency; show all measured baseline regressions within the agreed policy and target improvement beyond noise. Both APK hashes must be recorded. | **NOT VERIFIED.** No candidate-bound physical A/B receipt is recorded. Performance claims cannot be based on host tests, emulator-only runs, or estimates. |
| **G7 — install, upgrade, repair and rollback** | Exact baseline and candidate APK hashes, package/version/ABI and signer fingerprints; on a dedicated device with synthetic state, prove supported install-over without uninstall/data clear, data/settings/account-slot canaries, launch/route checks, patch verification and supported rollback. Record device fingerprint, commands/results and sanitized logs. Never use real user data. | **NOT VERIFIED.** J02 is plan only; no APKs or connected device were available in its recorded audit. A debug or re-signed APK is not upgrade proof. |
| **G8 — security, privacy and licenses** | Candidate/source-bound independent review: FFI bounds/lifetimes, secrets and diagnostics, permissions/exported components, account isolation, privacy behavior, dependency provenance/licenses/SBOM and vulnerability review. Attach sanitized report and named disposition of each finding. Do not include credentials, real account data or secret values. | **NOT VERIFIED.** I03 is a preliminary metadata review with unresolved signing/provenance work. H10 and I10 results must be attached; absence of a finding is not inferred from absence of a scan. |
| **G9 — release handoff and owner acceptance** | Final artifact SHA and provenance, changelog, known limitations, reproducible checkpoints, rollback path, completed G0–G8 receipts and explicit owner acceptance tied to this exact digest. Record acceptance identity/date in the approved release record. No publish/build/release action is implied by this scaffold. | **BLOCKED.** Candidate artifact is unavailable and upstream gates are unverified; no owner acceptance exists in this document. |

## J09 dependency receipts

| Backlog ticket | Required attached receipt | Current disposition |
|---|---|---|
| I09 — push/reconnect device QA | Controlled-device matrix for locked 10/20/30/60 minute runs and network transitions; exact candidate APK SHA, device/build fingerprint, synthetic test account/fixture ID, timestamps, observed delivery/reconnect behavior, logs and failures. No bypass or private message content. | `NOT VERIFIED` — no physical-device receipt identified. |
| E10 — final visual acceptance | Final theme/language/RTL/font/motion/device goldens; actual device/configuration, candidate SHA, route coverage, reviewer verdict and all deviations. | `NOT VERIFIED` — no final visual report identified. |
| H10 — ABI and localization final diff | Candidate-bound comparison of supported public descriptors, strings, routes, privacy behavior and localized package contents; commands, tool versions, exact APK SHA, findings and disposition. | `NOT VERIFIED` — no final report identified. |
| J08 — integrated candidate gate | Passed H08, G08 and B09 receipts all tied to the same candidate APK SHA; package/cert/ABI/ELF evidence and device proof. | `NOT SATISFIED` — see [integrated candidate gate](integrated-candidate-gate.md). |

## Device and artifact proof record

Create one row per actual device/configuration/run, not one broad statement covering a matrix. Use synthetic fixtures only. Add links to immutable logs, traces, screenshots and sanitized reports in the evidence column.

| Run ID | Gate / scenario | APK SHA-256 | Device model + build fingerprint / API / ABI | Variant + package/version + signer digest | Locale/theme/font/motion | Fixture ID + duration | Command/test IDs + result | Evidence links / reviewer |
|---|---|---|---|---|---|---|---|---|
| `—` | `NOT RUN` | `—` | `—` | `—` | `—` | `—` | `—` | `—` |

For artifact inspection, retain the exact APK bytes and sanitized outputs for `sha256sum`, `apksigner verify --verbose --print-certs`, manifest/package/version/permissions/exported-component inspection, ABI listing, and every packaged ELF's machine/build ID/dependencies/load alignment. Record the version of each inspection tool and the artifact SHA in each output. For device proof, record `adb devices -l` identity and `getconf PAGESIZE` when relevant; attach install/launch/instrumentation logs with private identifiers removed.

## Blockers and release decision

Current known blockers from the linked evidence:

1. The historical CI #315 APK is not retrievable in the recorded audit, so its reported SHA and signer cannot be independently rechecked; no candidate APK is identified.
2. J08 is not passed: B09 exact APK reproducibility, H08 integrated settings/plugin/updater QA and G08 physical media soak are unsatisfied.
3. J02 install-over, J03 device matrix and J04 regression sweep have no full device/current-run receipts in their status documents.
4. J09 dependencies I09, E10 and H10 have no final candidate-bound receipts identified in this checkout review.
5. G0–G9 have no single, immutable candidate identity and complete set of gate receipts.

**Release acceptance: BLOCKED / NOT APPROVED.** Reopen this review only after the exact candidate APK and dependency receipts are available. A successful compile, source audit, test plan, CI upload message, or historical checksum alone cannot satisfy artifact or device gates. Record failures and skipped coverage explicitly; do not translate missing evidence into a pass or claim “no loss.”

## Review sign-off (fill after evidence review)

| Role | Name/identifier | Date | Decision | Candidate SHA-256 | Review record |
|---|---|---|---|---|---|
| Independent QA | `PENDING` | `—` | `NOT REVIEWED` | `—` | `—` |
| Security reviewer | `PENDING` | `—` | `NOT REVIEWED` | `—` | `—` |
| Release owner | `PENDING` | `—` | `NOT APPROVED` | `—` | `—` |

