# D05 — canonical JSON encoding and nondeterminism rules

This refines `d05-differential-receipt-schema.md`. Hashes are over canonical semantic JSON, not log text or runtime object representations. The encoding is deliberately small so host Java and any candidate can produce the same bytes without relying on a platform JSON serializer.

## Canonical JSON bytes

1. Encode the JSON text as UTF-8 with no BOM and no trailing newline. Use no insignificant whitespace.
2. Object keys are ASCII field names and appear in ascending bytewise ASCII order. Arrays retain their semantic order; never sort rows, events, or entries for hashing.
3. Strings preserve their exact Unicode scalar sequence. Do not NFC/NFD-normalize, locale-fold, trim, or lowercase during encoding. Escape `"` and `\\`; encode control characters U+0000–U+001F as lowercase `\\u00xx`. Emit all other scalar values directly as UTF-8. Reject unpaired UTF-16 surrogates instead of silently replacing them.
4. Use JSON `null` only for explicitly nullable values and keep null distinct from `""`, `0`, `false`, and a missing required key. Required keys must always be present, including keys whose value is null.
5. Numbers are signed/unsigned decimal integers only, without leading zeroes except `0`; encode booleans as `true`/`false`. Reject NaN, infinities and floating point values. Time durations are integer nanoseconds or milliseconds in separately named fields.
6. Hash the exact resulting bytes with SHA-256 and render the digest as 64 lowercase hexadecimal characters. Hashes never include their own digest field.

For this schema, canonical object keys are ASCII, so bytewise ordering is unambiguous. String values are not normalized because normalization could hide Java/Rust differences in query or metadata behavior.

## Snapshot encoding

The snapshot hash input is an object with exactly these keys:

```json
{"account_slot":0,"catalog_name":null,"controller_generation":null,"entries":[{"album":"","author":"Snow","downloaded":true,"dialog_id":42,"message_id":7,"position":0,"title":"Dawn"}],"filter_generation":2,"load_generation":1,"schema":"d05-snapshot-v1","user_id_hash":null}
```

For every entry, require the exact keys shown above. `entries` remains in source/catalog order. `position` is a zero-based contiguous integer. IDs and account slot are integers from production owner state; `user_id_hash` is a stable, salted hash in the receipt and may be null only when the test fixture has no account identity. `controller_generation` must be null if the owner has no generation concept; do not synthesize one. `catalog_name` is null for all-catalog loads and otherwise the exact stored route key (`recent`, `favorites`, or `list/<name>`). Metadata null handling must match the actual candidate contract: if the projection snapshot normalizes null to empty text, encode that captured value as `""` and separately record source-null flags only if the UI/source contract makes them observable. Never mix raw source metadata and captured metadata in one digest.

Hash this object as `snapshot_sha256`. Keep category, group key, raw query and normalized query in the event record; those values determine projection but are not part of the entry snapshot itself. Their event fields use the same canonical JSON rules.

## Output encoding

Hash final output as an object with exactly these keys:

```json
{"category":4,"group_key":null,"loading":false,"rows":[{"content":{"album":"","author":"Snow","downloaded":true,"group_count":null,"group_name":null,"kind":"song","selected":false,"title":"Dawn"},"stable_id":{"account_slot":0,"dialog_id":42,"kind":"song","message_id":7},"position":0},{"content":{"album":null,"author":null,"downloaded":null,"group_count":2,"group_name":"Snow","kind":"group","selected":false,"title":null},"stable_id":{"group_name":"Snow","kind":"group"},"position":1}],"schema":"d05-output-v1","selected_category":4,"selected_group":null,"selected_playlist":null,"empty":false}
```

Rows are ordered exactly as rendered. Song stable IDs are `(kind, account_slot, message_id, dialog_id)`; group stable IDs are `(kind, exact group_name)`. Content keys are required for every row and nullable where the row kind does not use that field. This keeps a song identity match separate from content changes. `rows_sha256` hashes only the `rows` array with canonical JSON; `output_sha256` hashes the full output object. The separately recorded booleans (`identity_match`, `order_match`, etc.) are computed by field-wise comparison of the decoded objects, not by hash equality alone.

The snippet is illustrative. Before generating receipts, freeze the exact required field set and schema version in the runner; do not conditionally omit unused keys.

## Permitted nondeterministic receipt fields

These may vary across runs and must stay outside `snapshot_sha256`, `rows_sha256`, and `output_sha256`:

- `receipt_timestamp`, host name, process ID, exact thread names and JVM/native runtime version;
- raw `monotonic_ns`, wall-clock timing, elapsed duration, CPU time, memory samples and trace filenames;
- opaque request/job IDs and raw numeric generation counters, provided each is also mapped to stable local aliases (`request_1`, `load_1`, `filter_2`) and event order is preserved;
- callback scheduling time and worker/main thread names. Normalize thread *roles* to `ui`, `worker`, `storage_io`, or `unknown` for comparisons while retaining the raw name outside hashes;
- exact process-local addresses, object identity hashes, allocator values, random temporary paths and log line numbers.

The following are semantic and cannot be normalized away: request submission order; which request completes/applies; normalized query; category/group/list key; account slot and owner identity; captured source order; callback role; applied/rejected decision and reject reason; ordered stable IDs; visible row content/order; selected/loading/empty state; exception class/outcome; and whether the dialog/view is released. For generation counters, compare equality relationships and stale-result decisions after aliasing, not the raw counter values. Do not alias across account owners or reset points.

If a field’s variation could change what the user sees or whether an old result mutates current UI, it is not permitted nondeterminism. Record the field and make the paired case fail until the difference is explained by an explicit contract.
