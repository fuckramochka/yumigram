# F06 — Java entity/span offset contract

Status: source-only crosswalk. No Java/Rust differential or Android span rendering was run.

| Operation | Java behavior in the inspected path | F07 candidate boundary |
|---|---|---|
| Coordinate unit | `String.length()`, `charAt()`, and `Spannable` indexes count UTF-16 code units. `MediaDataController` derives entity offset/length from `getSpanStart()` / `getSpanEnd()`. | `java_utf16_len(&str)` returns code units for valid Rust Unicode strings. It can represent numeric boundaries inside a supplementary scalar, but Rust `str` cannot represent an unpaired surrogate. |
| Range shape | Entity span starts at `offset`, has `length`, and uses the half-open end `offset + length`. `setSpan` and `subSequence` receive that end. | `EntityRange { offset, length }` normalizes one start/end pair only; it does not install spans or preserve entity list semantics. |
| Guard | Skip `length <= 0`, `offset < 0`, or `offset >= text.length()`. | `normalize_java_entity_range` has these guards. |
| Overrun | For ordinary positive values, clamp `length` to `text.length() - offset`; the source entity object is mutated. | Candidate returns a bounded end without mutating a Java entity object. |
| Ordering | `MessageObject.addEntitiesToText` makes a new `ArrayList` and stable-sorts by `offset`; equal offsets preserve input order. The list copy is shallow. | No list ordering or tie behavior is modeled. |
| Overflow | Java computes `offset + length` as signed `int`; overflow can make the comparison false and preserve an excessive positive length. | Candidate widens and uses saturating addition, so its result differs on such inputs. Caller bounds and desired compatibility remain unverified. |
| Entity policy | After range validation, entity kind, manual-parse mode, overlap removal, and blockquote/pre/diff branches affect actual spans. | No entity kind, overlap, flags, rendering, or caller mutation is represented. |

The source sites are `MessageObject.addEntitiesToText` around lines 8494–8509 and 8753–8770, and `MediaDataController` span-to-entity conversions around lines 7532–7665. These establish local Android string-index behavior; they do not independently establish TL/server wire-offset semantics.

## Differential cases needed

- BMP text, supplementary scalars, offsets between surrogate halves, and combining marks.
- Empty text; negative/zero length; negative offset; offset exactly at text length; ordinary overrun.
- Equal offsets preserving input order; shallow-copy identity; observable entity-length mutation after clamp.
- Overlap and entity-kind branches through the production Java caller, separately from the helper.
- Bounded extreme signed-int cases to capture Java wraparound versus the Rust widened/saturating calculation.

F06 remains an inventory and F07 remains an isolated helper. A same-input Java oracle and candidate receipt must compare retained/skipped entities, order, pre/post lengths, and half-open spans before claiming parity. Rendering, shaping, accessibility, and wire-protocol checks remain separate.
