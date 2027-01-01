# F06 — Java text/span offset crosswalk

**Status: source crosswalk only.** This documents current Java indexing evidence and the narrow F07 helper boundary. No tests or runtime checks were run.

## Offset convention supported by source

- Java `String.length()`, `charAt`, `subSequence`, and Android `Spannable` start/end offsets are indexed in **UTF-16 code units**. In `MessageObject.java`, the entity guard at approximately 8505–8509 compares `entity.offset` and `entity.offset + entity.length` to `text.length()`, clamps overrun to that length, and later uses `[start, end)` with `spannable.setSpan(...)` and `subSequence(start, end)` (approximately 8754–8770). These are half-open ranges; `end` is excluded.
- `MediaDataController.java` obtains offsets with `getSpanStart()` / `getSpanEnd()` and computes entity length as `end - start` (for example around 7532–7665); it also reads `charAt()` using those same offsets. This independently shows that span/entity coordinates follow Java string indices, not UTF-8 byte positions or Unicode scalar indexes.
- For supplementary characters, Java indexing permits a boundary between the two surrogate code units. The F07 range helper preserves that numeric boundary. The source range guard itself does not require code-point boundaries; whether a particular visual span at a split surrogate renders meaningfully is a separate Android behavior to oracle-test.
- Bidi changes visual order but not these logical string offsets. No claim about visual placement, shaping, grapheme boundaries, locale-sensitive matching, or plural rules follows from this crosswalk.

## Ordering, mutation, and edge behavior

- `MessageObject` copies the entity list, sorts by `offset`, and returns comparator equality for equal offsets. Java's list sort is stable, so equal-offset elements retain their input order. The copy is shallow: the loop mutates `entity.length` while clamping, so the underlying entity objects can also be mutated. A parity fixture should record both ordered results and mutation visibility rather than assume the source objects are untouched.
- The observed guard skips `length <= 0`, negative offsets, and offsets at or beyond `text.length()`. Ordinary overrun is clamped to the string end. The Java addition `offset + length` uses signed `int`; F07 instead widens and uses saturating addition. Extreme values that overflow Java `int` are therefore not proven equivalent. Resolve reachable bounds and test this boundary before claiming exact malformed-input parity.
- Span application has caller- and entity-specific branches after range validation (including filtering, overlap removal, and separate blockquote/pre/diff handling). F07 intentionally does not model ordering, entity kinds, overlaps, span flags, or caller mutations. It covers only one guard/clamp loop.
- MessageEntity protocol units remain a separate boundary. This source crosswalk establishes Android/Java string indexing for these local code paths; it does not redefine or independently prove the generated TL/server contract.

## Relation to the existing oracle and candidate

`text-span-oracle.md` correctly calls for UTF-16 fixtures and distinguishes logical offsets from rendering. It should add two source-specific assertions to its fixture expectations: equal-offset sorting preserves input order under the Java stable sort, and clamping mutates the entity object even though the list itself was copied. It should keep overflow as an explicit unresolved compatibility case.

`Tools/rust-migration/f07-text/src/lib.rs` has `java_utf16_len` and a single-range normalizer. Its supplementary-scalar example verifies numeric UTF-16 length and permits a surrogate-interior endpoint, but its tests are self-contained synthetic checks, not calls to the production Java oracle. It neither decodes a requested UTF-16 slice nor reproduces Java span installation, entity sorting, overlap behavior, mutation, or TL wire handling. The helper is not integrated into `yumi-core` or Android callers.

**F06 remains a source inventory, not an executable oracle. F07 remains partial and not differentially verified.** Before broadening the candidate, freeze a bounded Java fixture adapter that records text, input entity identity/order, pre/post offset and length, applied half-open span ranges, and outcome for each entity kind. Include BMP, supplementary scalars, combining sequences, bidi text, equal offsets, overlap cases, empty/end boundaries, ordinary overruns, and bounded overflow cases. Keep shaping and accessibility checks in Android.
