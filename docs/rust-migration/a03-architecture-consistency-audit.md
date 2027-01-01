# A03 architecture consistency audit

**Result: CONSISTENT AS A PROPOSAL; NOT IMPLEMENTED OR APPROVED FOR RUNTIME.** Compared A03 with A06, B05/A07 backlog contracts, and current E/F/G candidate and adapter-gate reports. No source changes made.

## Boundary check

| A03 boundary | Cross-check | Finding |
|---|---|---|
| Android owns View, lifecycle, accessibility, system APIs and effects | A06 keeps JNI thin and disallows View/MediaSession/database/network ownership in Rust. E10/F10/G10 reviews keep the current owners. | Consistent. No approved report moves these responsibilities. |
| Java/Kotlin facade owns stable API, account generation, backend selection and fallback | A06 assigns lifecycle/account ownership to facade. Music worker and domain adapter gates require owner/generation checks before applying results. | Consistent as a target. No implemented app facade, generation integration, selector, or crash-loop policy is evidenced. |
| Narrow versioned batch bridge into existing `tgrust` | A06 specifies fixed-width types, version/size, bounds, status codes and borrowed-pointer lifetime. Isolated candidates are not wired. | Consistent. Concrete per-slice ABI and B05 handshake remain prerequisites. |
| Rust only owns pure bounded transforms/state | Candidate gates for profile, list, media and reducer keep rendering, file/network IO, and effects with legacy owners. | Consistent. Candidate crates are isolated, not proof that boundary works in the app. |
| Existing native engines keep their own roles; no duplicate MTProto/crypto/codec/store | A03 and B03 preserve MTProto, wallet, twidget and existing native/codecs. A06 explicitly leaves UniFFI, MTProto and twidget APIs independent. | Consistent; no contradictory proposal found. |
| Legacy remains default/fallback until parity, measurements and rollback | A06 allows fallback only for recoverable status/load/capability failures; fatal native abort cannot fall back in-process. Retirement ADR requires two stable releases and tested rollback. | Consistent with an important limit: “fallback” is not recovery from SIGSEGV/abort. A03/A06 state this; selector design must preserve it. |

## Decision dependencies and gaps

1. **A03 still proposed.** It names A02/A05/A06 review as pending. A02 is incomplete with all parity entries unverified. A05 has a partial inventory; it does not yet prove every persisted key, transaction/rollback invariant, or schema history.
2. **B05 is absent.** Backlog requires a no-op capability handshake, full native link, and unchanged legacy behavior when ABI/library is unsupported. No handshake or app build receipt exists.
3. **A07 is absent.** Its default-legacy, per-backend flags, safe failure and generation checks are currently design-only at most; no Java/Kotlin selector is implemented or tested.
4. **Per-slice contracts are not yet sufficient to implement one common bridge.** Music has uncertain callback executor and incomplete Java oracle; profile lacks exact `ProfileGiftOrbit` oracle; list/search lacks complete ordering/Unicode/row contract; media candidates omit IO/decoder ownership. A06 correctly leaves exact symbols, limits and async model to slice-specific review.
5. **Candidate Rust crates are outside app wiring.** LRC/music-index/waveform/geometry, F07 text, F08 search and I05 reducer candidates have local tests, but none establishes JNI linkage, `tgrust` integration, ABI availability, per-account generation checks, user-visible parity or benchmark benefit.
6. **Backend failure semantics need precise implementation review.** Before A07, distinguish unsupported ABI/load or typed recoverable status (legacy may run) from invalid/corrupt output, side effects already executed, and fatal abort (cannot safely retry legacy in the process). Ensure a candidate never publishes effects before result validation.
7. **Bridge performance and ownership remain unproven.** No C07 end-to-end bridge measurement or device receipt demonstrates that snapshot conversion/copying, JNI call and result application preserve A03’s intended benefit.

## Disposition

No direct architecture contradiction was found between A03 and A06 or the E/F/G reports. The meaningful inconsistencies are status/implementation gaps: documents describe desired boundaries, while handshake, selector, integration, runtime proof and measured benefit do not exist. Keep A03 as a proposal. Do not mark A03/B05/A07 complete based on these consistency checks, and do not wire candidates until their own oracle and dependency gates pass.

## Evidence checked

- `YUMIGRAM_RUST_MASTERPLAN.md` §§3–5, 10–11; `YUMIGRAM_RUST_BACKLOG.tsv` A03/A06/A07/B05.
- `adr/architecture.md`, `adr/ffi.md`, `inventory-existing-rust.md`, `retirement.md`.
- `profile-projection-audit.md`, `player-kernel-integration-gate.md`, `f10-list-projection-retirement-review.md`, `media-adapter-boundary.md`, `media-retirement-review.md`, `domain-adapter-gate.md`, `music-worker-snapshot-design.md`, `a10-retirement-evidence-crosswalk.md`.
