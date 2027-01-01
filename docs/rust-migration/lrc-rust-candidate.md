# D08 — LRC Rust candidate

**Scope:** isolated `yumi-core::lrc`; not exported through JNI and not wired into playback. Java reference: `TMessagesProj/src/main/java/org/telegram/ui/music/LrcParser.java`; source tests: `TMessagesProj/src/test/java/org/telegram/ui/music/LrcParserTest.java`.

Implemented timestamp tags, 1–4 digit minutes, seconds validation, 1–3 digit fractions, first global offset, multiple/repeated line cues, enhanced word cues, stable line-time ordering, 5000 cue guard, clamping and UTF-16 word offsets. Added source-derived synthetic corpus cases for repeated timestamps, metadata/malformed lines, offsets, repeated karaoke, stable ties and supplementary Unicode.

**Evidence:** `cargo test --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml` passed (4 total crate tests, including 2 LRC tests); `git diff --check -- TMessagesProj/jni/yumi-core/src/lib.rs TMessagesProj/jni/yumi-core/src/lrc.rs` passed.

**Parity limit:** the Java tests were read as the source oracle but could not be executed in this environment (no Java runtime). Therefore the Rust tests are expected-value tests transcribed from Java source behavior, not an executed Java-vs-Rust differential run. Further compare edge cases for Java `String.trim`, UTF-16 substring alignment, malformed tag placement, and `long` overflow before any integration. `cleanTrackQuery`, active-line lookup and UI display semantics remain outside this D08 candidate. The existing Android parser remains authoritative.
