# D08 — LRC parity gap audit

**Disposition: PARTIAL; Java remains authoritative.** `yumi-core/src/lrc.rs` is an isolated parser candidate. It is not exported through JNI or connected to playback. The Rust test notes record four crate tests total, including two LRC tests; Java/JUnit was not executed and no differential receipt exists.

## Covered by the candidate

- Line and enhanced-word timestamp syntax, 1–4 minute digits, two second digits, 1–3 fraction digits, and fraction padding.
- Global offset, repeated line cues, repeated karaoke timing, stable ordering for equal clamped times, malformed/metadata lines, 5000-cue guard, and UTF-16 word indices.
- The two Rust LRC tests cover representative ordering/fractions, malformed input, positive offset, repeated chorus timing, and supplementary Unicode indexing.

## Required parity evidence still missing

1. **Executed Java differential oracle:** D08 requires source/differential tests. Freeze a corpus derived from `LrcParserTest` and compare Java and Rust outputs for line count/order, clamped line times, text, optional word list, word times, and UTF-16 spans. Java tests were read but not run, so current expected values are not differential evidence.
2. **Source test coverage:** Current LRC tests do not demonstrate the Java cases for negative offsets, offset located after a lyric row, word tags with `:` fractions, whitespace-only enhanced segments, empty input/null, or the 5000-cue reset behavior. Add every source test as a named paired case and capture actual Java output before treating it as parity.
3. **Malformed-format edge cases:** Compare Java regex behavior with the byte scanner for timestamp tags embedded in text, adjacent/malformed tags, overlong minute/fraction digits, invalid seconds, offset case/sign/length, and malformed enhanced tags. The parser’s accepted inputs must match the Java patterns, including how unmatched characters remain in text.
4. **Unicode and trimming:** Differentially cover supplementary characters before/inside/after word spans, combining marks, and Java `String.trim()` boundaries. Rust explicitly models UTF-16 offsets and U+0000–U+0020 trimming, but that correspondence is not yet validated against Java outputs.
5. **Repeated-cue semantics:** Java repeated line cues share the same `words` list object; Rust clones word values into each line. Confirm identity is not observable by downstream consumers or preserve shared ownership if parser-level object identity is part of the intended contract. Also compare negative offset and repeated-cue clamp behavior for both line and word times.

## Closure sequence

1. Extend the frozen corpus from every `LrcParserTest` case plus malformed/Unicode boundaries above; preserve inputs and Java outputs as fixtures.
2. Run Java/JUnit and Rust against the same corpus, then record toolchain, commands, counts, and a byte-stable differential receipt.
3. Keep playback, active-line/word lookup, and `cleanTrackQuery` outside this parser gate unless D08 scope explicitly includes those APIs; if integrated later, give them separate contracts and tests.
4. Only after parity passes, review the FFI ownership/lifetime/batching boundary and playback lifecycle gate. This report authorizes no integration or retirement.
