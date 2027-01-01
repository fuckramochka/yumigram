# F10 — List projection retirement review

Status: **BLOCKED — no integrated list-projection candidate exists in the F04/F09 evidence.** This review is a retirement decision record only. It makes no implementation changes and does not authorize deleting, disabling, or replacing the Java list path.

## Evidence reviewed

Scope is limited to the F04 and F09 records:

- `docs/rust-migration/f04-row-projection-readiness.md` marks the Rust row projection **not implemented**. It says the Java row-projection contract is incomplete, lists missing filter, unread/topic, row-generation, mutation-order and stable-ID semantics, and records no list trace or performance claim.
- `docs/rust-migration/list-search-device-qa.md` marks F09 **not run**. It says F05 adapter integration is not confirmed, the device list is empty, and all device scenarios remain unrun. It requires an exact APK, fixture, commands and output artifacts before any scenario can count as run.

## Retirement decision

There is no candidate implementation or integrated backend identified by these records to retire. The F04 Java oracle and the existing list path remain the only supported behavior described here. F09 supplies no parity or device evidence that could justify changing that state.

The F10 criteria are therefore not demonstrated:

- **No removed public ABI:** no candidate boundary or removal diff is identified, so ABI impact cannot be reviewed.
- **Measurable benefit:** F04 explicitly reports no trace or performance evidence; F09 has no executed device measurement.
- **Old default and rollback:** F04/F09 identify no accepted integrated candidate, default switch, or tested rollback path.

Disposition: **do not retire or alter the legacy list projection. Keep F10 blocked and preserve the current Java behavior.** This is not evidence that the Java path is obsolete or that a Rust path is slower; neither comparison exists in the reviewed records.

## Evidence required to reopen F10

1. F04 must first have an exact Java oracle and reviewed candidate whose row identity, ordering, grouping, flags, click targets, bounds and owner-generation behavior are compared against it.
2. F09 must contain accepted device receipts for all applicable scenarios, exact APK/fixture identifiers, command outputs, parity results, and measured baseline/candidate results.
3. The retirement proposal must identify the exact code/API surface considered for removal, show there is no removed public ABI, record measurable benefit, and provide a verified path back to the old default.

Until those inputs exist, F10 remains a blocked review with no code action.
