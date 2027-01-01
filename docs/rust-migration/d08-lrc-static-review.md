# D08 LRC candidate: concrete static discrepancy

Compared `TMessagesProj/jni/yumi-core/src/lrc.rs` with `LrcParser.java` and `LrcParserTest.java`. This review did not run tests.

- **Repeated-cue word-list identity is not preserved.** Java constructs each repeated `Line` with the same mutable `ArrayList<Word>` (`result.add(new Line(..., parsedWords, ...))`). The Rust loop clones `parsed_words` into every line. Since Java exposes `Line.words` publicly and callers can mutate the list, mutation or identity checks on one repeated line are visible through its siblings in Java but not in Rust. Either preserve shared-list semantics if this API is in scope, or explicitly narrow the parity contract to immutable/read-only consumers and verify that downstream code never mutates it. This is also noted as an open question in `d08-lrc-parity-gap-audit.md`.

Other reviewed parser paths—ASCII timestamp grammar, offset extraction, Java-style trim, repeated line timing, cue cap, and stable line-time sort—show no additional concrete mismatch from static comparison alone. That is not Java/Rust differential evidence; Java tests remain unrun and playback integration remains out of scope.
