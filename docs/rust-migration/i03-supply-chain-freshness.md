# I03 — supply-chain metadata freshness

**Disposition: PARTIAL; public metadata review remains valid at HEAD `c350160e9194215f36eabc895b7c34a916b4791c`.** This pass was read-only and did not fetch remotes, inspect secrets/keystores, build, or run tests.

- Gradle wrapper currently pins `gradle-9.9.2-bin.zip` and validates the distribution URL. This is a repository pin, not independent provenance verification.
- Eight `Cargo.lock` files are present: `rust-bundle`, `gram-wallet`, `twidget/rust`, `twidget/client`, `yumi-core`, `yumi-search-index`, `Tools/rust-migration/f07-text`, and `Tools/rust-migration/i05-reducer`. The last four migration candidates are in the dirty/untracked workspace; they are not evidence of a release dependency gate.
- Compared the four candidate `Cargo.toml` roots with their lockfile root package entries. Each lock names the matching local package/version (`yumi-core 0.1.0`, `yumi-search-index 0.1.0`, `yumigram-text-f07 0.1.0`, `yumi-local-reducer-candidate 0.1.0`); all four manifests have empty dependency sections and each lock contains only that root package. No manifest/lock root mismatch or third-party Cargo dependency is visible in these candidate roots. This does not cover build-script inputs, generated artifacts, target-specific flags, or any production Cargo root.
- Recursive submodule status still shows 29 uninitialized gitlinks. `.gitmodules` has a pair of crossed jlatexmath section names and paths; both declared paths exist in the gitlink inventory, but the naming mismatch needs owner cleanup before automating inventory by section name. No remote SHA or license claims were revalidated.
- Workflow text inspected uses `actions/checkout@v4` and artifact upload actions. The searched workflow/build metadata did not show an SBOM/CycloneDX, dependency vulnerability gate, or provenance-attestation step. This says nothing about external GitHub settings or other services.
- The supply-chain review’s warnings about tracked signing configuration and missing independent secret/release-policy evidence remain open. No secret values or signing files were read in this pass.

**Next evidence:** owner review of signing config and Actions access; canonical gitlink mapping plus remote/license review; generated SBOM and vulnerability results for Gradle, Cargo, gitlinks and native prebuilts; exact-artifact provenance/reproducibility receipt.
