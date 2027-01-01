# H07 — policy boundary discrepancies

Compared `h07-scope-decision.md` with the current H06 inventory and updater owners. This records only policy boundaries that need sharper wording; it does not approve or implement H07.

## Discrepancies to preserve in the gate

- **H06 fixture item 8 is broader than delta reconstruction.** It mentions package/signature/version/ABI rejection and installer dispatch. These are separate Java policy/handoff checks, not part of the proposed pure Rust reconstruction oracle. Keep their receipts in the integrated updater gate; do not require Rust to duplicate them or count reconstruction parity as satisfying them.
- **There is more than one installer handoff path.** The source has ordinary update, developer Actions update, and local patch flows. The patch path validates the reconstructed file and same-signer/package/version policy, then sends a `FileProvider` content URI through the Android installer intent. H07’s phrase “standard Android installer” should not collapse these distinct verified-capability paths or bypass the explicit user-confirmation UI on local patch import.
- **Handoff result is not installation success.** `Tools/updater-tests/README.md` explicitly distinguishes dispatching/opening the simulated system installer from confirmed installation. Any H07/H08 evidence must label this as handoff only; update-over-existing and post-install version must be observed separately on a controlled device if claimed.
- **Signer authority stays with Android package metadata and existing Java checks.** H06 says reconstruction binds bytes/digests, but a digest only proves equality to the declared target bytes. Preserve the existing package-manager signer, package, version and ABI policy and Android installer verification; neither a patch header nor Rust output may confer trust.
- **App-private staging is an effect boundary.** H06 reconstruction streams to a caller-provided app-private directory and cleans failed staging. The pure Rust candidate receives/returns bounded bytes only; it must not select paths, publish staged files, replace installer-visible files, or own cleanup. Java remains the owner of staging and cancellation.

## Sources

- `docs/rust-migration/updater-oracle.md` (H06 fixture 8, policy tests and handoff limits)
- `docs/rust-migration/h07-scope-decision.md`
- `TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiPatchImporter.java`
- `TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiUpdateManager.java`
- `TMessagesProj/src/main/java/org/telegram/ui/YumiUpdateActivity.java`
- `Tools/updater-tests/README.md`, `PatchInstallPolicyTest.java`, `check_patch_import_route.py`
