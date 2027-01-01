# H08 evidence map refresh: H02–H06

**Disposition: H08 remains NOT SATISFIED.** This review reconciles `h08-integrated-acceptance-report.md` with the current source crosswalks. It found no new execution receipt and no reason to change the gate verdict.

| Area | Latest source evidence | H08 map assessment |
|---|---|---|
| H02 plugin ABI | `h02-signature-source-crosswalk.md` inventories the Kotlin interface and Python mappings. The original checker is method-name-only; source signatures and overload annotations still do not establish JVM/DEX descriptors or Chaquopy dispatch. | H08 is right to require exact candidate DEX comparison and runtime dispatch. Keep “source method-name parity” explicitly source-only. |
| H03 settings backup | `h03-parser-source-crosswalk.md` identifies the Java parser and multi-store apply path; the source-extraction check needs `org.json` and has no result here. The lifecycle checker uses a stub parser. `h03-parser-source-crosswalk.md` also notes apply can partially write across stores. | Clarify the existing H08 phrase “synthetic checker coverage” as unrun parser-subset/lifecycle scaffolding; it is not full schema 1–11 differential, export/import, atomicity, or crash evidence. H08 already lists these missing gates. |
| H04 facade | `h04-checker-scope-audit.md` records that the checker validates fixture metadata/hook-name presence, Kotlin/Python source mappings, selected overload types, and selected hook parameter order. It does not execute the fixture, compare full descriptors, or prove callbacks/errors. | H08 correctly asks for descriptor and recording-adapter evidence. The latest audit narrows what the source preflight itself supports; do not read the fixture as a lifecycle/runtime test. |
| H05 synthetic plugin | `h05-synthetic-checker-scope.md` confirms structural metadata/hook/overload checks only. It does not load a plugin, invoke settings/actions, test callbacks, or check stale results. | H08's “synthetic source-level checker” statement is current. Native actions/settings and lifecycle remain uncovered. |
| H06/H07 updater | `h06-updater-gap-audit.md` and `h06-oracle-source-crosswalk.md` inventory Python/Java source tests and entry points, all without a run receipt; no shared golden trio or patch-importer integration test is in place. H07 remains optional, with no Rust kernel. | H08 is current: validate the existing Java updater path if no Rust delta is packaged. Require byte reconstruction, rejection, installer-policy and candidate-bound evidence. |

## Corrections and remaining H08 proof

- No reviewed H02–H06 source note claims a new passed runtime gate. Existing “checker passed” references remain limited to source-level preflights and must not be promoted to H08 results.
- The H08 report's H03 wording should distinguish the parser-subset source-extraction checker from the stub-parser lifecycle check. Neither has a result here, and neither proves multi-store restore safety.
- The H08 exact-candidate requirements remain: one APK identity and signer/flavor/ABI; DEX and plugin-flow evidence; settings import/export with before/after owner-scoped synthetic state; updater reconstruction and rejection results; Android device/API receipt; exact commands and outputs.

No tests, checkers, builds, or device flows were run for this review.
