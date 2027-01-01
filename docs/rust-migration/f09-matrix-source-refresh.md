# F09 — source refresh

Status remains **NOT RUN**. The current F09 matrix covers the required device classes; this note maps newer source audits to it and records two explicit additions for execution.

| Source finding | Existing F09 coverage | Execution addition |
|---|---|---|
| F04 projection contract is incomplete: draft dates, filter pin overrides, unread/topic state, synthetic/archive/header rows, tie behavior and route generations are not frozen. | F09-01, F09-04, F09-06 | Before device runs, bind a versioned Java oracle vector set. Include draft-vs-message dates, equal pin/date ties, archive/header/chooser rows, and filter/topic changes during a pending query. If no oracle exists, mark parity NOT RUN. |
| F05 has no integrated adapter or verified selector/fallback. UI rows and click routing remain Java-owned; position is not identity. | F09-04, F09-06, F09-07 | Candidate device scenarios are blocked until F05 adapter-level stale-result, fallback, close and stable click-ID checks pass. Legacy-only runs may establish baseline receipts, not Rust E2E evidence. |
| F07 UTF-16 helper has isolated tests, but no full Java differential for span/entity policy. | F09-03 | Keep search highlight parity separate from entity-span parity; record exact UTF-16 offsets and Java oracle output for supplementary and combining sequences. |
| F08 prototype has 4 isolated Rust tests; lowercase normalization, ranking, capacity sizing, slot reuse and generation semantics lack Java parity. | F09-02 through F09-05 | Add a Java oracle receipt for locale-sensitive query cases, tie/ranking order, capacity eviction/update behavior, and slot reuse after logout/login. Do not infer these from crate tests. |

Current execution state: `adb devices -l` is empty; exact candidate APK and integrated F05 backend are unavailable. Therefore F09-01…08 remain **NOT RUN**, and no memory, latency, visual, accessibility, account-isolation or end-to-end parity result is claimed. Use synthetic fixtures only. Preserve the existing receipt template in `list-search-device-qa.md`; this note does not replace it.
