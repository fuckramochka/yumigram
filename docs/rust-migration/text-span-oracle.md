# F06 — text/span Unicode oracle inventory

Read-only source inventory for a future pure-text candidate. Source paths are current checkout paths; no runtime or device behavior is claimed here.

## Evidence

- `TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java`: entity runs use `entity.offset` and `entity.offset + entity.length`; bounds are checked against `text.length()` and overlong lengths are clamped. Entity copies are sorted by ascending offset; same-offset comparator returns 0, so there is no explicit secondary ordering contract. Android spans are attached to `Spannable` using these same offsets.
- `TMessagesProj/src/main/java/org/telegram/messenger/MediaDataController.java`: parses/adjusts entity positions from Android span start/end and performs entity range comparisons; several transformations use UTF-16-oriented Java `String` indexing.
- `TMessagesProj/src/main/java/org/telegram/messenger/SendMessagesHelper.java`: message entities are forwarded through send/edit paths; wire-level entity compatibility remains governed by Telegram TL behavior and must not be changed by a local text helper.
- `TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java` also includes presentation-specific entity handling. Font shaping, bidi rendering, accessibility and visual span appearance stay in Android.

## Oracle contract to capture

1. Represent source string exactly and express ranges in Java UTF-16 code units (Android `String.length`, `Spannable` offsets). A Rust implementation must explicitly convert/validate UTF-16 indexing; UTF-8 byte offsets and Unicode scalar counts are not interchangeable.
2. Preserve entity kind, input order for equal offsets unless a specific caller sorts differently, start/end exclusivity, and invalid-range behavior for each caller. Observed `MessageObject` rendering skips `length <= 0`, negative offsets and offsets at/after string length, and clamps ranges extending beyond the string.
3. Preserve span/entity overlap rules per call site. Do not merge adjacent ranges or normalize Unicode unless the Java oracle does.
4. Preserve exact text bytes/code points; normalization, case folding, grapheme segmentation and locale-sensitive transforms require separate explicit contracts.
5. Leave bidi layout, shaping, line breaks, glyph metrics and Android `Spanned` rendering to Android.

## Fixture outline (synthetic only)

- ASCII baseline: `ab cd`, ranges at start, middle, end, zero length, negative and out-of-bounds.
- Supplementary scalar: `A😀B`; ranges covering the two UTF-16 surrogate units, the whole scalar, and boundaries adjacent to it. Record Java UTF-16 offsets and Rust conversion result.
- Combining sequence: `e\u0301x`; preserve decomposed sequence and ranges across base/combining mark.
- Emoji sequences: variation selector, skin modifier, ZWJ family/profession sequence, regional-indicator flag; distinguish code units, scalars and grapheme clusters.
- RTL/bidi: Arabic/Hebrew mixed with Latin digits and punctuation, with entity ranges on each run; oracle compares logical offsets only, not rendered placement.
- Overlap matrix: nested, crossing, adjacent and same-offset ranges across two entity kinds; preserve caller-specific stable order and outcomes.
- Malformed cases: empty text, offset == length, negative offset, length <= 0, integer overflow candidate, end beyond length. Keep overflow behavior explicit and bounded before addition in any Rust code.
- Locale cases: Turkish I, Greek sigma, accented text, and mixed scripts only if a concrete transform is selected; do not assume Java and Rust locale behavior matches.

## Missing evidence / limits

- No F06-specific executable oracle or text/span test file was found in the current `Tools` inventory during this audit. This is source evidence, not proof that no tests exist elsewhere or in submodules.
- Exact per-entity overlap semantics span multiple methods; a test harness must call the same method/configuration as production rather than use a simplified reimplementation as its expected output.
- MessageEntity TL offsets may have protocol-defined units and server validation requirements. Confirm against the generated schema/upstream contract before any send/edit path work; this inventory does not redefine wire units.
- No Rust implementation or performance claim is part of F06. Add fixtures and differential runner before considering F07.
