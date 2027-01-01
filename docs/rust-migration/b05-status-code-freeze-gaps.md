# B05 status and no-op freeze gaps

**Status: unresolved; no numeric constants or structure sizes were changed.** This note reconciles the no-op handshake sketch with A06 and the architecture fallback rule.

## Values not frozen

- ABI major/minor values, inclusive minimum-minor rule, behavior for a newer caller minor, and supported-version range have no assigned numbers.
- Request and response structure sizes, field offsets, minimum accepted prefix, future suffix handling, and which side supplies each `struct_size` have no byte counts or offsets.
- `int32_t` status values are names only. The handshake sketch lists `OK`, `UNSUPPORTED_ABI`, `INVALID_ARGUMENT`, and `UNSUPPORTED_CAPABILITY`; the general FFI ADR also lists `INPUT_TOO_LARGE`, `BUFFER_TOO_SMALL`, `CANCELED`, and `INTERNAL_ERROR`. B05 has not selected its subset or mapped each invalid case to a status.
- Capability bitset width, known-bit assignments, reserved-bit behavior, and the exact zero-output representation have no frozen widths or masks.
- Output initialization on non-OK results is unspecified: the handshake sketch requires a fully deterministic output on success, but does not say whether error paths zero the structure, leave it untouched, or write a supported-version/size prefix.

## Unsupported cases whose result is undecided

The sketch says null output, undersized structure, unknown major, and unsupported version are rejected, but does not assign statuses or specify exact safe read/write behavior for each. It says unknown capability bits are ignored by the caller; it does not settle whether an unknown requested bit is rejected or returned as unsupported. Missing library/symbol is outside the function status space and must be handled by the facade before calling it. Ordinary non-OK status or unsupported capability can select legacy before feature work; process-fatal abort cannot fall back in-process under `panic = "abort"`.

## Freeze required before implementation

Approve a numeric status table, ABI-version compatibility table, both struct sizes/layouts and minimum-prefix rule, capability width/bit map, null/undersized/unknown-bit outputs, and the caller's legacy decision for each status. Then add shared header/layout assertions and tests. Until those values and cases are frozen, B05 remains **NOT STARTED**; no implementation should infer numbers from the generic A06 status list.
