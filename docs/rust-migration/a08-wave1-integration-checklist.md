# A08 — Wave 1 integration checklist and branch isolation runbook

Status: **BLOCKED — prereq evidence is incomplete.** This is a planning and handoff document. It does not authorize integration, merging, pushing, production-source edits, or release activity.

## Current prerequisite snapshot

Observed in the shared checkout on branch `optimization`, HEAD `c350160e9194215f36eabc895b7c34a916b4791c`:

| Gate | Backlog | Evidence observed | A08 disposition |
|---|---|---|---|
| A04 ownership map | `NOT_STARTED` | `docs/rust-migration/OWNERSHIP.md` exists as an untracked file. It defines per-file owners, one-writer rules, and worktree isolation, but its own status says it is a working Wave 0 rule set and has not been handed off/accepted. | Present as a draft; obtain owner handoff and accepted ownership map before integration work. |
| A07 selector facade | `NOT_STARTED` | `docs/rust-migration/adr/backend-selector.md` is contract/design only. It explicitly blocks implementation until B05 passes. `docs/rust-migration/noop-capability-handshake.md` says B05 is not implemented or linked; exact A06 ABI constants and Android link/load/fallback receipts are missing. | Blocked. Do not wire a backend or treat a Rust crate in the tree as selector evidence. |
| J05 independent Wave 1 gate | `NOT_STARTED` | D05 is a test plan and says D04 is unimplemented and C04 has no device trace. C06 is blocked/not measured with no APK pair, device trace, or A/B samples. J04 is inventory only and says the baseline suite was not run; Java/CMake and an attached device were unavailable in its recorded audit. | Blocked. No objective gain, unchanged UI/data, full build, or smoke receipt is established. |

The working tree already contains unrelated and untracked work, including a modified `Tools/player-tests/MusicLibraryFilterTest.java`, untracked plans/docs, and untracked Rust directories. None of these are assumed to be accepted A08 inputs. Preserve them; do not reset, stash, clean, checkout, or cherry-pick over this worktree.

## Entry gate

Do not begin A08 integration until all boxes have evidence attached to the ticket or a reviewed receipt:

- [ ] A01 names the exact accepted parent commit and tree; baseline/submodule state is recoverable.
- [ ] A04 owner has handed off the ownership map, and the integrator has reserved the exact candidate and receipt paths.
- [ ] A06 FFI contract and B05 no-op capability handshake have reviewed ABI constants, linked-symbol evidence for supported ABIs, and missing/unsupported-library legacy fallback evidence.
- [ ] A07 selector implementation is reviewed on its own ticket: legacy default, independent per-feature flag, capability check, bounded snapshot/result, generation/lifecycle rejection, recoverable-error fallback, and no UX change.
- [ ] D-wave patch set is explicitly enumerated by ticket, owner, base SHA, patch SHA, allowed paths, feature IDs, and reviewer. No inferred or unreviewed patch is included.
- [ ] J05 independent verdict and receipts demonstrate D05 lifecycle correctness, C06 objective A/B gain on the same physical ARM64 device/fixture/build profile, J04 baseline regression results, unchanged UI/data behavior, full supported build, and smoke. Attach exact commands, exits, artifact hashes, raw traces, and what was not verified.
- [ ] Candidate parent SHA is frozen only after those receipts are accepted. If any upstream dependency changes, rerun the affected review/gates against the new parent.

The backlog prerequisite list for A08 is A04, A07, and J05. Their own dependencies remain binding; A08 cannot waive A07's B05 gate or J05's D05/C06/J04 requirements.

## Integration checklist (after entry gate opens)

1. Record the frozen parent commit/tree, submodule SHAs, accepted ticket IDs, reviewed patch SHAs, and exact owned paths in the A08 receipt.
2. Create an isolated integration worktree from that exact accepted parent. Keep the current shared `optimization` worktree untouched.
3. Apply only the listed, reviewed patches in dependency order. Prefer one patch at a time; after each, record resulting commit and changed paths. Stop on unexpected paths, conflicts, interface drift, or modified submodule pointers.
4. Review the combined diff against the ownership map. Confirm one writer per shared file, no unrelated local state, no signing/config changes, and no protocol, chat, profile, media, plugin, updater, storage-schema, or transport changes outside the accepted scope.
5. Run the exact full-build, host/native, instrumentation, device smoke, and benchmark commands required by accepted tickets and J05. Preserve command output and exact artifacts; a compile alone is not parity or device acceptance.
6. Verify default behavior remains legacy, feature flags are independent of feature visibility, stale owner generations are rejected, and the user-facing list/order/callback/persistence contract matches the Java oracle.
7. Have an independent reviewer compare the candidate to the frozen parent and replay the receipts. Record pass/fail/blocked per gate; never turn absent evidence into a pass.
8. Freeze candidate SHA/tree, source diff, APK/ELF hashes where applicable, benchmark raw data, test receipts, known blockers, and the revert commit/path. Keep the candidate isolated for review. Any merge, push, production build, or release needs a separate explicit instruction from the owner.

## Branch/worktree isolation runbook

Use these commands only after the entry gate is open and an accepted parent SHA has been recorded. Substitute the approved SHA and a new, unused directory. Do not point the worktree at an existing path.

```bash
git status --short --branch
git worktree list --porcelain
git show --no-patch --format='%H %T %D' <accepted-parent-sha>
git worktree add -b rust/w1/a08-integration <new-worktree-path> <accepted-parent-sha>
git -C <new-worktree-path> status --short --branch
git -C <new-worktree-path> submodule status --recursive
```

Confirm the new worktree is clean, its HEAD is exactly the accepted parent, and all submodule SHAs match the accepted baseline before applying anything. A dirty or mismatched result is a stop condition; do not repair it with reset/clean or by copying from the shared tree. Ask the owning ticket writer for an immutable patch/commit based on the accepted parent.

For every accepted patch, record the patch SHA and expected paths first, inspect the diff, then apply it in the isolated worktree using the agreed mechanism. After application:

```bash
git -C <new-worktree-path> status --short
git -C <new-worktree-path> diff --check
git -C <new-worktree-path> diff --stat <accepted-parent-sha>...HEAD
git -C <new-worktree-path> diff --name-status <accepted-parent-sha>...HEAD
```

If a patch conflicts or touches an unowned/unexpected path, stop and return it to its writer for a rebased/re-reviewed patch. Do not resolve by editing shared production files or by pulling in extra commits. After the candidate is reviewed, retain the worktree and receipt until the integrator explicitly closes the review; no merge/push/release is part of A08 preparation.

## Revert and evidence receipt template

```text
status: BLOCKED | IN_PROGRESS | REVIEW | ACCEPTED | REJECTED
accepted_parent_commit/tree:
submodule_manifest:
accepted_inputs: [ticket, owner, base_sha, patch_sha, reviewer]
candidate_commit/tree:
changed_paths:
build_commands_and_exit_codes:
host_native_commands_and_exit_codes:
device_model_api_abi_and_fixture:
smoke_commands_and_receipts:
benchmark_raw_trace_paths_and_summary:
UI_data_and_generation_parity_receipt:
APK_ELF_hashes_if_built:
known_blockers_and_unverified_items:
revert_commit_or_exact_patch_reversal:
reviewer:
```

Rollback for a candidate is an isolated revert of the exact accepted A08 patch commits, or discarding the isolated candidate worktree after its evidence is archived. Do not roll back by changing shared `optimization`, deleting user data, changing signing, or substituting an APK with an incompatible signer/version.
