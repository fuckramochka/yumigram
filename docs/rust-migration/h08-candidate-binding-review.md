# H08 source-check candidate binding review

**Disposition: NOT SATISFIED.** This review compares H08 source-check notes with the J09 artifact-identity rules. It does not run a checker or bind source output to a packaged candidate.

## Identity rule

`release-acceptance.md` requires one immutable candidate APK identity for the whole review: retained APK bytes, recomputed SHA-256, package/version/variant, signer, ABI/native inventory, and a candidate identity token equal to that APK SHA-256. J09 further says every H08/J08/J09 dependency receipt must name the same candidate SHA. A Git commit/tree can identify source inputs, but cannot substitute for the candidate APK digest or prove which artifact was built from those inputs.

## H08 source checks

| Check/evidence | What it reads | Candidate binding available? |
|---|---|---|
| H02 `check_engine_contract.py` | Kotlin interface and Python source; method-name coverage only | No. A source result can be associated with a recorded tree if its command/output is retained, but it contains no APK bytes, DEX, or candidate SHA binding. |
| H04 `check_h04_source_compat.py` | Kotlin interface, Python `@joverride` annotations, synthetic fixture; selected overload types and hook parameter order | No. It is a source preflight, not a compiled-descriptor or packaged-plugin check. |
| H05 `check_h05_synthetic_compat.py` | Synthetic fixture source, Kotlin overload counts, hook/mapping structure | No. It parses source and does not load the fixture in the app. |
| H03 parser-subset checker | Extracted production parser subset plus synthetic JSON; requires host `org.json` | No result is recorded because the required classpath is unavailable; even a host result would not prove candidate Android import/export. |
| H03 lifecycle checker | Backup lifecycle harness with a stub parser | No. This is not the real schema parser or integrated settings flow. |
| H06 Python/Java updater suites and static route check | Source tests, temporary interop data, source/manifest text | No candidate receipt is recorded. Current evidence is a source/test inventory, not an execution result or signed APK import. |

Earlier reports that a source checker passed remain source-level claims only. They lack a retained execution receipt naming the source tree, command, checker version, fixture revision, exit code, and output; more importantly, they do not identify an APK SHA. No listed source check reads the exact candidate APK and proves its packaged DEX or runtime behavior.

## H08 consequence

Keep the source checks as preflight inputs, with their scope labels. H08 still needs all artifact-dependent plugin descriptor/dispatch, backup preservation, and updater-flow receipts tied to a single candidate APK SHA-256, plus device/API details and retained commands/results. J09 currently records candidate APK bytes and digest as unavailable and the identity token as unset; therefore no H08 source check can be treated as candidate-bound acceptance. Do not infer H08 PASS from source-tree parity, checker output, successful compilation, or artifact metadata alone.

No tests, checkers, builds, or device flows were run for this review.
