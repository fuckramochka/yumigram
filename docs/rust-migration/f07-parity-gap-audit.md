# F07 — parity gaps for the UTF-16 range candidate

**Status: PARTIAL / NOT DIFFERENTIALLY VERIFIED.** The isolated crate at `Tools/rust-migration/f07-text` covers one `MessageObject` guard/clamp loop. It is not `yumi-core/text.rs`, is not in `rust-bundle`, and has no JNI or Android caller. Its three synthetic unit tests establish only its local helper behavior.

## Candidate matches supported by source

- `java_utf16_len` counts UTF-16 code units, so `A😀B` has length 4; it intentionally permits offsets inside a surrogate pair, as Java `String` indexing does.
- `normalize_java_entity_range` skips nonpositive lengths, negative offsets, and offsets at/after text length; it clamps an ordinary overrun to text length. These correspond to the inspected `MessageObject.java` loop around lines 8505–8509.
- The helper does not sort entities, mutate entity objects, inspect entity kinds, merge ranges, or implement Android spans. Those responsibilities remain outside its current contract.

## Unverified parity gaps

1. **No Java differential oracle:** fixtures in `text-span-oracle.md` are a proposed inventory, not an executable expected-result corpus. Run identical inputs through the production Java path and candidate before claiming parity.
2. **Ordering, ties, and mutation:** Java creates a new `ArrayList` but copies the same mutable entity references, then uses stable `Collections.sort` by offset; equal-offset entities retain their prior relative order. A clamp writes the shortened length back to that shared entity object, so it also changes the caller-visible entity. Candidate models none of this list behavior or mutation.
3. **Entity kinds and overlap:** no tests establish kind filtering, nested/crossing/adjacent range outcomes, or caller-specific span application. The source loop has `useManualParse` and entity-type branches after range validation which the helper omits.
4. **Overflow compatibility:** Rust widens to `usize` and uses `saturating_add`; the Java source adds two signed `int` values before comparing. If that sum overflows negative, Java skips the clamp branch and the original positive length can survive into later `int` end calculations. The Rust helper instead returns a bounded end. Establish reachable input bounds and compare the intended behavior against actual callers; do not assume exact overflow parity.
5. **Invalid and empty text cases:** candidate tests cover several guards but do not provide a differential table for empty strings, `offset == length`, maximum integer values, negative lengths, or every end-overrun boundary.
6. **Text semantics outside ranges:** no implementation or proof covers bidi/logical ordering, locale transforms, normalization, plural rules, or grapheme behavior. Android keeps shaping, visual layout, accessibility, and `Spanned` rendering.
7. **Protocol boundary:** the helper must not redefine `MessageEntity` wire offset units. Validate generated TL/server semantics separately before applying any conversion to send/edit flows.
8. **Integration and performance:** there is no bridge, lifecycle, failure fallback, benchmark, or evidence that this helper is a measured hot path. F07 alone cannot authorize routing or replacement.

## Closure evidence

- Freeze a bounded helper contract and synthetic fixture table, including malformed and supplementary-character cases.
- Add a differential runner that invokes the matching Java production behavior and compares retained/skipped ranges, resulting lengths, order, and entity identity/type where applicable.
- Confirm integer bounds from actual callers and protocol constraints; explicitly resolve the overflow difference.
- Only after parity, measure a real call path and proceed through the approved bridge/fallback and F09 device QA gates. Until then, keep the Java path authoritative.
