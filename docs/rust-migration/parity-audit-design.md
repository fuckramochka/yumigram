# J01 — parity audit design

Status: **design only; no application parity claim**. Source baseline for this task: current checkout on `optimization`; exact commit must be copied from `baseline-manifest.json` when available. Masterplan requires every reachable route to have an ID, source, UI/SDK contract, dependencies, fixture, checkpoint, backend, status, evidence and owner. Unknown evidence stays `NOT VERIFIED`.

## Record shape

Use one row per user-visible action or externally observable contract, not one row per Rust crate. Required fields: `id,area,route/action,source symbol/path,observable contract,dependencies,fixture/oracle,checkpoint,backend,status,evidence,owner,known baseline defect`. Keep evidence links to commands/results or exact artifacts; a source grep is inventory evidence, not runtime parity. Status values: `NOT INVENTORIED`, `NOT VERIFIED`, `PASS`, `BASELINE DEFECT`, `BLOCKED`; `PASS` requires all applicable evidence for that row. Never infer a parent area PASS from sampled children.

## Independent acceptance categories

| Category | Minimum independent evidence per applicable route |
|---|---|
| Identity / install | Manifest and compiled package/flavor/version, exported components, permissions, deep links, providers, pending intents; install-over with matching cert and preserved app identity. |
| Data / account isolation | Synthetic fixtures for SQLite and preferences, namespace/type/version inventory, restart/rollback, account switch and stale-generation cancellation. No real account data. |
| Telegram protocol / ordinary flows | Exact schema/constructor and flags; differential request/update/error/cancel/retry ordering; instrumentation through supported chat, edit/delete, reactions, polls, topics, search, albums, stories, bots/mini apps and other live routes. |
| Media / calls | Voice, round video, stream boundaries, seek/resume, queue, lyrics, waveform, artwork, notifications, audio focus, Bluetooth, background/PiP/orientation and network/error lifecycle. Synthetic/open fixtures plus device results for lifecycle/performance. |
| Profile V2 | Own/other profile permissions, balance/rating/gifts/music/status, tabs, gestures/zoom, locked/unavailable values and NFT motion against source contract and visual/device replay. |
| Yumior | All routes/settings/search/favorites/shortcuts, style and orbit gestures/physics, themes, reduced motion, RTL, font scale, TalkBack and navigation. Golden plus interaction/device evidence. |
| Locale / accessibility | English, Ukrainian, Russian, German, system locale switching, cloud packs where supported, plural/fallback, RTL, TalkBack and scaling. Resource inventory alone is insufficient. |
| Plugins | Public Java/Kotlin names/descriptors/visibility, callbacks, lifecycle/classloader/permissions/SDK, reflection entry points and supported plugin exercise. Do not claim unsupported APIs as pass. |
| Privacy / security | No new data channel/telemetry/export/permission; bounded and redacted logs; account boundaries; secret-safe static and runtime review; license/provenance evidence. |
| Update / repair | Signed APK identity, ABI/version/base hash, actual `.yumpatch` import and installer confirmation, interrupted/repair/rollback paths and retained data. |
| System integration | Push/Doze/background/reboot/FCM, foreground service, alarms, share/document picker and URI grants, launcher shortcuts and accessibility. Instrumented or device evidence as applicable. |
| Performance / reliability | Frozen baseline, seeded dataset, repeated A/B with variance and device/build details; p95/jank/PSS/battery and soak. Functional parity is exact; performance tolerance does not waive lost behavior. |

## Gate mapping

Apply masterplan G0–G9 row-by-row: G0 source/dependency/toolchain and inventory; G1 Rust/FFI quality and ownership; G2 differential/property/negative tests with old tests retained; G3 full Android/native build and supported ABI/flavor descriptors; G4 actual Android route instrumentation; G5 visual/touch/accessibility/locale; G6 physical-device A/B; G7 install/upgrade/repair/rollback; G8 privacy/security/license; G9 exact release artifact, digest, changelog, limitations and owner acceptance. A build or host test cannot satisfy G4–G9. Missing device access is `NOT VERIFIED`, never implied pass.

## Existing evidence sources found

- `YUMIGRAM_RUST_MASTERPLAN.md` sections 1.2, 2, 15–18, 20 define contracts, gates and evidence rules.
- `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` and `YUMIOR_DESIGN.md` are named visual/native acceptance sources.
- Existing test directories include `Tools/profile-tests`, `Tools/standard-tests`, `Tools/player-tests`, `Tools/android-smoke`, `Tools/updater-tests`, `Tools/media-stability-tests`; determine route coverage before assigning any pass.
- Backlog J01 asks for an independent acceptance list; J09 remains the final gate matrix and J10 the release handoff. This file does not replace either.

## Known gaps / next actions

- No complete `FEATURE_PARITY.csv` or exhaustive route inventory is established by this design. A02 must enumerate every live reachable route from source/resources/controllers and attach owners/oracles.
- Existing scripted/static checks vary in scope; audit each script's assertions and execution environment before counting it as evidence. Physical device and test-account scenarios remain unverified until receipts exist.
- Cross-link each A02 row to one or more categories above, then record exact command, exit status, artifact/device/build, result and unresolved limitations. Do not edit backlog status to DONE based on this design.
