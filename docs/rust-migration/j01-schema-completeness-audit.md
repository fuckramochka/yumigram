# J01 — schema completeness audit

Status: **PARTIAL / inventory not exhaustive**. This audit compares the J01 design, Masterplan §2 and G0–G9, and the two current CSV registers. No parity is promoted to PASS.

## Current register shape

`FEATURE_PARITY.csv` has 44 data rows; `docs/rust-migration/feature-parity-route-additions.csv` has 18 more (ROUTE-21..38). Both parse as 13 columns, with unique IDs within each file and all current statuses `NOT VERIFIED`. The additions are not merged into the primary register, so consumers must read both. The extra-route work itself records that route discovery remains open.

The schema covers the Masterplan §2 fields by combining user-facing name/action in `route/action` and adding `area` plus `known baseline defect`. J01's longer shape also adds no separate behavioral assertion: its `observable contract` is represented by Masterplan's UI/SDK contract field.

## Proof fields still missing or implicit

- No explicit `acceptance_category` field links a row to the J01 identity, data, protocol, media, profile, Yumior, locale/accessibility, plugin, privacy, updater, system-integration, or performance categories. `checkpoint` only identifies G0–G9 and does not state which independent category evidence is required.
- `evidence` is free text. It has no required artifact URI/path, command and exit status, APK/build digest, device/OS/variant, fixture digest, or run timestamp fields. The prose requires these facts, but the CSV cannot consistently query or validate them.
- There is no explicit baseline source revision/toolchain identity in a row. J01 says to obtain the source commit from `baseline-manifest.json` “when available”; the current checkout audit found no such file. Record the real baseline SHA/toolchain separately before making any `PASS` decision.
- `known baseline defect` has no normalized defect ID or reproduction/owner link. The column can capture a description but cannot reliably distinguish a verified pre-existing defect from an unverified suspicion.
- There is no per-row gate result breakdown. A single `status` can hide a G2 pass with G4/G5/G8 still unrun; J01 correctly forbids promoting sampled children, so store gate receipts separately or add a normalized gate-evidence register.
- No explicit candidate identity / legacy-fallback observation field exists. This matters for distinguishing “candidate was exercised and fell back” from “candidate was never selected.”

These are reporting gaps, not permission to claim a row failed or passed. Until a machine-readable receipt schema is agreed, keep the row `NOT VERIFIED` and link detailed receipts from the free-text evidence cell.

## Route coverage and consistency

- The 44 primary rows are broad buckets rather than a full action-level inventory. `CHAT-03`, `CHAT-04`, `MEDIA-04`, `PROFILE-01`, and `ROUTE-20` explicitly group multiple actions or source families. J01 and the Masterplan require every reachable route/action, so each needs source-derived child rows before A02 can claim completeness.
- The 18 additions extend route discovery across News, business tools, filters, proxy, wallet/security, profile editing, payments/passport, intents, transcription settings, and Yumigram settings. They remain separate from the 44-row file and all are unverified; do not treat the combined 62 rows as exhaustive.
- The two files each parse cleanly with 13 fields and no duplicate IDs internally. The prior integration report says addition IDs do not collide with the primary IDs. Preserve that cross-file uniqueness check when the registers are joined.
- Some current evidence cells refer to documents or test sources without immutable run receipts. Static source presence is inventory evidence only, as J01 says; it does not satisfy Android routes, visual/accessibility, install, security, or performance gates.

## Smallest useful next step

Keep the existing register untouched for this audit. For A02, enumerate child actions from manifests, launch/deep-link dispatch, settings registries, controllers, and user-visible source routes; assign stable IDs and owners. In parallel, define a receipt sidecar keyed by row ID and checkpoint, with artifact digest, exact command/result, fixture digest, device/build identity, and timestamp. Link those receipts from `evidence`. Only then can a reviewer determine whether each applicable G0–G9/category gate has evidence without overloading the route CSV.

No shared CSV was edited. No tests, builds, or device checks were run.
