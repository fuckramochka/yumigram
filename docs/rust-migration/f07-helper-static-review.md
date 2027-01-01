# F07 helper — source-level divergence examples

Scope: static comparison of `Tools/rust-migration/f07-text/src/lib.rs` with the `MessageObject` guard/clamp loop described in `f06-oracle-source-crosswalk.md`. No tests or Java execution were performed.

## Concrete divergences

| Input / Java state | Java source behavior | Rust helper behavior | Why parity is not established |
|---|---|---|---|
| `text.length() = 4`, entity `{offset: 2, length: 9}` | Guard accepts the start, clamps the shared entity in place to `length = 2`, and the applied end is 4. | Returns `Keep { start_utf16: 2, end_utf16: 4 }`; the copied `EntityRange` stays at length 9 and there is no mutation result. | Numeric end matches for this ordinary overrun, but the observable entity state does not. Callers can observe the modified entity after Java processing. |
| `text.length() = 10`, entity `{offset: 1, length: i32::MAX}` | `offset + length` wraps as signed Java `int` to `-2147483648`; the `> text.length()` clamp branch is skipped. Later Java end arithmetic uses the same wrapped value. | Widened addition produces a positive value and clamps the returned end to 10. | Deliberately different malformed-range behavior. Actual reachability and required compatibility are unresolved. |
| Two entities with equal offsets, supplied in order A then B | `Collections.sort` is stable: A remains before B. The Java code sorts references and may later mutate their lengths. | The function accepts one range at a time; it cannot sort or preserve list order. | No list-level ordering or identity semantics are modeled. |
| Java text containing an unpaired surrogate, e.g. UTF-16 units `[0xD800, 'x']` | `String.length()` is 2 and the guard can retain ranges over either code unit. | A Rust `&str` cannot represent an isolated surrogate; `java_utf16_len` only measures valid Unicode scalar strings. | The helper cannot supply a corresponding Rust text input without an explicit representation/conversion policy. |

## Matches supported by the current helper

For valid Rust strings and non-overflowing integer ranges, its numeric guard agrees with the inspected source for nonpositive length, negative offset, start at/after text end, and ordinary overrun. Its UTF-16 length also agrees for BMP, combining, and supplementary scalar text. These are local numeric correspondences, not a Java differential result.

## Boundary to keep explicit

The candidate's `RangeResult` only reports a half-open numeric range. It does not model entity identity, shallow-list copying, in-place length mutation, stable list ordering, entity-kind branches, overlap handling, span flags, or Android `Spannable` behavior. A future differential fixture should record pre/post entity values and identity/order in addition to returned/applied ranges. It should either bound away signed overflow or specify and test the Java overflow behavior, and state whether isolated UTF-16 surrogates are in scope.

F07 remains **PARTIAL / NOT DIFFERENTIALLY VERIFIED**. This review changes no source or test files.
