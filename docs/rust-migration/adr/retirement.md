# A10 — Architecture retirement audit

**Status: NOT READY / no removal approved.** This is a gate definition and current-state assessment, not authorization to delete or disable legacy code. Reviewed against Masterplan §§5, 10, 11 and backlog A10 (depends on A09 and J10).

## Retirement rule

The only implementation eligible for removal is one proven obsolete for a bounded feature slice. `RUST_DEFAULT` is not retirement: the legacy fallback must remain available. `RETIRED` requires two stable releases with evidence that the old backend was not called, a tested rollback release/path, supported-ABI evidence, and explicit owner approval. The plugin ABI facade is expressly retained. Do not remove shared Telegram/native engines, protocol or crypto code, Android lifecycle/UI ownership, or any component merely because a Rust candidate exists.

## Required evidence before any proposal can pass

1. A complete `FEATURE_PARITY.csv` for the slice, with each reachable action mapped to implementation and oracle; no grouped or unknown action silently marked verified.
2. Differential/property/error-boundary results against the Java/native reference, plus lifecycle, account ownership, accessibility and device acceptance applicable to the slice.
3. Release-like performance evidence showing the candidate is useful end-to-end, with same-device baseline, variance and regressions recorded. No LOC or microbenchmark-only claim.
4. Supported flavor/ABI and 16KB-page checks; exact APK digest, package/version/certificate and matching native symbols/build IDs; reproducible build evidence.
5. Two stable release receipts proving the legacy route was unused, with bounded feature flags and opt-in diagnostics that do not capture payloads.
6. Tested rollback on a supported install path, including data readability and unchanged schema/upgrade behavior. No destructive downgrade or concurrent dual writer.
7. Caller inventory, exact source paths, dependency/submodule impact, deletion diff, independent review, and owner approval. Release approval is separate from this ADR.

## Current evidence and gaps

- The current tree has an existing aggregated `tgrust` bundle and legacy Java/C++ layers. B03 and A03 describe their ownership boundaries; they do not show an obsolete implementation.
- A02's parity register is incomplete and all current rows are `NOT VERIFIED`. No feature slice has the full route-level parity proof required above.
- Rust work so far consists of isolated candidates and models (for example LRC, music index, waveform, UTF-16 range handling, search index and reducer). They are not wired into the application and do not establish `RUST_DEFAULT`, two release histories, or absence of legacy calls.
- B01/B04/B07 remain incomplete: no reproducible baseline build, exact APK inspection, or matching APK/ELF symbol proof. C02/C04/C05/C06 lack benchmark-module/device traces and measured A/B evidence.
- No staged release receipts, tested rollback APK, complete supported-ABI/16KB evidence, or owner retirement approval are present in this checkout.

## Decision

**A10 cannot pass now. Keep all legacy implementations and fallbacks.** Re-open only after A09 staged rollout policy and J10 owner handoff are complete, and after the seven evidence groups above exist for a named slice. At that point produce a slice-specific ADR listing exact deletions and proof links; this document alone never authorizes a change.

## Sources

- `YUMIGRAM_RUST_MASTERPLAN.md` §§5, 10, 11 (modes, supported ABI/release evidence, retirement restrictions).
- `YUMIGRAM_RUST_BACKLOG.tsv`: A09, A10, J08–J10.
- `docs/rust-migration/adr/architecture.md`, `docs/rust-migration/adr/ffi.md`, `docs/rust-migration/inventory-existing-rust.md`.
- Current `FEATURE_PARITY.csv` and the baseline/build/artifact reports under `docs/rust-migration/`.
