# B09 — build input binding review

**Disposition: BLOCKED / NOT RUN.** Static review only; no APK was fetched, no build was run, and no bytes were compared.

The existing B09 checklist has the right high-level pair: one CI reference and one independent rebuild, matching source/build identity, independently recomputed APK size/SHA, and package/signer/ABI/ELF checks. The receipt still needs stronger binding where a commit SHA alone is insufficient:

| Input | Required binding for both members | Current gap |
|---|---|---|
| Dirty source | Hash the complete materialized source tree or a deterministic manifest of every tracked, modified, and untracked build input (path, mode, size, SHA-256). Include generated/configured files that reach Gradle/CMake. `clean/dirty` and `git diff --stat` are labels, not content identity. | Worktree is dirty; no complete input manifest exists. |
| Recursive submodules | For every recursive gitlink, bind expected gitlink SHA, checked-out `HEAD`, tracked diff, untracked files, and their content hashes. Separate unavailable/uninitialized source from a clean initialized checkout. | All 29 gitlinks remain uninitialized. |
| Dependency resolution | Bind each consumed lockfile plus repository/artifact checksums for resolved dependencies, Gradle dependency verification metadata, and whether resolution was offline or used a populated cache. | No historical resolution receipt or cache identity. |
| Toolchain/container | Bind executable/package checksums or immutable image digest, not only version strings/tags; include wrapper distribution checksum, compiler/NDK/CMake/Rust target versions, and runner image. | Historical image digest and exact host packages are incomplete. |
| Environment/config | Record build-affecting non-secret values (locale, timezone, epoch, build-number inputs, feature flags, NDK/SDK paths, Rust flags, Gradle properties); redact credential values but preserve whether they were set and safe identity hashes where needed. | No historical environment receipt. |
| Command/artifact flow | Preserve exact argv, working directory, exit code, logs, produced file path, job/attempt, artifact ID and immutable downloaded object identity. Recompute size/SHA from retained original APK bytes. | Raw Actions #315 metadata and APK/sidecar bytes unavailable. |

Use distinct fields for **reported** and **observed/recomputed** values. A field set to `UNKNOWN` must keep the pair `BLOCKED`; it cannot be inferred from the masterplan or a CI success label. For a dirty source state, an identical APK digest alone is useful output evidence but does not prove equal or complete build inputs. The reference/rebuild pair should be `PASS` only after both input manifests are complete and match and the unmodified APK bytes have equal recomputed size and SHA-256. Any source, tool, dependency, environment, workflow, or target change starts a new pair identity.

This review adds no claim of byte reproducibility and leaves the existing B09 gate blocked.
