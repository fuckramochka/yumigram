# B06 — Cargo CI readiness review

**Status: design only / blocked by B05.** This note proposes a small host-only Cargo lane and records repository blockers. It does not authorize CI changes, Rust integration, dependency changes, or execution of checks. No workflow was changed and no Cargo/test command was run for this review.

## Current CI and toolchain evidence

- `.github/workflows/build.yml` runs the Android build in the repository Docker image and has plugin SDK checks. It has no direct Cargo formatting, test, Clippy, or lockfile check step.
- `.github/workflows/host-checks.yml` is a five-minute offline Java/Python regression job. It runs `Tools/run_host_checks.sh`; it does not install Rust or invoke Cargo.
- The remaining workflows are badge and Android smoke workflows; none invokes Cargo. Existing Rust prebuild scripts do use `cargo ... --locked`, but those are part of native build paths, not an independent host CI gate.
- The checked-in Rust toolchain pins are split: `rust-bundle` and both `twidget` roots pin Rust 1.99.1; `gram-wallet` pins 1.96.1. `rust-bundle` also lists Android targets. The `yumi-core`, `yumi-search-index`, `i05-reducer`, and `f07-text` roots have no root toolchain pin in the current inventory.
- Eight manifest/lock roots are inventoried in `gitlinks-lock-inventory.md`. The last four entries in that inventory are isolated migration candidates, not members of the app bundle. `twidget/rust` is a separate runtime/process boundary; it must not be folded into `rust-bundle` checks as though they were one workspace.
- The plan currently contains candidate commands (`cargo fmt --check`, `cargo test --locked`, `cargo clippy --locked --all-targets -- -D warnings`), but does not define a per-root matrix or prove those commands are host-compatible for all listed roots.
- B05 remains `NOT_STARTED`; the B05 note states the no-op handshake is not implemented or linked and the A06 ABI constants remain undecided. B06 is explicitly dependent on B05 in `YUMIGRAM_RUST_BACKLOG.tsv`.

## Safe host-only lane proposal, after B05 closes

Keep the first Cargo job separate from the Android release build and run only on an ordinary Linux host runner. Its purpose is source formatting, host unit coverage, linting where supported, and verifying that Cargo does not need to rewrite committed locks. It must not build or link an Android static library, produce a second runtime, or claim ABI/native integration coverage.

1. **Use an explicit root matrix.** Give each approved Cargo root its own working directory, manifest path, lockfile, and toolchain selection. Never rely on root discovery or a single root-level Cargo workspace: these roots are intentionally isolated. Start with roots that B05 review explicitly approves for the lane. Candidate crates can be added only after their source/lock provenance and ownership are accepted.
2. **Install exact toolchains from each applicable `rust-toolchain.toml`.** For unpinned roots, do not silently inherit the runner's current stable. First approve and record a toolchain pin; until then, mark the root blocked or exclude it with an explicit reason. Keep `rustfmt` and `clippy` components explicit for each selected toolchain.
3. **Run formatting per approved root.** Use `cargo fmt --all --check --manifest-path <root>/Cargo.toml` from that root. This is a formatting check only and should not rewrite files.
4. **Run host tests only for roots reviewed as host-safe.** Use `cargo test --locked --manifest-path <root>/Cargo.toml` with the runner's native host target. Do not pass Android targets in this lane. If a root has host-incompatible build scripts, native requirements, or target-specific assumptions, record a separate reason and defer it to the integrated/native lane rather than weakening the check.
5. **Run Clippy on the same approved host roots.** Use `cargo clippy --locked --all-targets --manifest-path <root>/Cargo.toml -- -D warnings` only after checking that `--all-targets` does not accidentally activate unsupported native/Android code. Any exceptions should be root- and lint-specific, reviewed, and documented; no blanket allow.
6. **Enforce lock immutability.** Keep `--locked` on dependency-resolving commands, fail if a manifest has no committed lock where policy requires one, and verify the checkout remains clean for all manifest/lock paths after the lane. Never run `cargo update` or accept generated lock changes in CI. Hashes from the B02 inventory can be used as provenance receipts, not as a replacement for `--locked`.
7. **Publish concise evidence.** Report each root, pinned toolchain, host target, exact command, exit status, and lockfile before/after digest. Distinguish host checks from Android ABI builds and from B05 symbol/load/fallback evidence.

The matrix should not initially include the production `rust-bundle` or `twidget/rust` as host tests merely because their manifests exist. Their dependency trees are tied to submodules and Android/native integration; successful host-only checks would not prove the supported ABI matrix. `twidget/client` and `gram-wallet` likewise need owner review of their dependency and target behavior before inclusion. Existing standalone candidate crates may be good host-test candidates, but they are not automatically production-approved simply because they compile in isolation.

## Blockers before implementation

- **B05 gate:** no handshake implementation/link receipt yet. B06 must remain pending until the dependency is closed and its scope is reviewed.
- **Toolchain policy:** four roots lack a root pin; the actual workflow currently does not set up Rust. CI must not pick an implicit floating toolchain.
- **Root classification:** the eight roots are separate contexts, and several are uninitialized-submodule dependent, isolated, or candidate-only. Owners need to approve the exact matrix and what “per-target evidence” means for host versus Android targets.
- **Host compatibility:** source inspection does not establish that every test/lint target in each manifest can execute on Linux host. Target support and any system-library/tooling requirements need a reviewed matrix.
- **Workflow ownership/approval:** the backlog calls for “approved CI config”; this readiness document is not that approval. No workflow changes should be made from this note alone.
- **Evidence boundary:** host fmt/test/Clippy/lock checks cannot prove JNI ABI correctness, symbol presence, no duplicate Rust runtime, Android linking, or fallback behavior. Those remain B05 and later native gates.

## Reopen criteria

After B05 is closed, prepare the explicit root/toolchain/host-target matrix and confirm each root's host-safe commands. Then implement the gate in `Tools/rust-migration/gates`, verify lock immutability and evidence output, and present the concrete workflow diff for review under the approved CI configuration scope. Keep Android cross-target build and archive/symbol evidence in the native lane; do not treat this host lane as the full B06 definition of done.
