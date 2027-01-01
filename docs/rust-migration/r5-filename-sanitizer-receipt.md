# R5 filename sanitization — exact existing security semantics, lower allocation

`FileLoader.fixFileName(String)` is part of document deserialization (TLRPC
sets `file_name_fixed`) and file selection/download handling. It previously
compiled and applied the same regex on each filename, then trimmed. The
actual Java change preserves its public signature, null behavior, unchanged
reference behavior, and EXACT existing blacklist: U+0001..U+001F, U+007F,
U+202E, `< > : " / \\ | ? *`. All other UTF-16 units are retained. Java
`String.trim()` is still applied AFTER removing blocked characters.
No path, download, storage, permission, or file security checks outside this
function are modified; this is not a change in which names are accepted.
A builder is allocated only when the first removed character occurs and copies
unchanged spans in bulk; clean names use the same `trim()` result directly.

## Proof and measurement

Original exact T32 source `c350160e9194215f36eabc895b7c34a916b4791c`,
FileLoader Java blob `b1d54ae325cabfb29e4fa771f1c650a76fc00ce0`.
The reproducible host extraction compiles the original regex, precompiled
regex comparator, actual production direct scan, and Rust JNI comparator,
without touching real files. **12,374,330 exact assertions** passed:

- All 65,536 BMP UTF-16 code units, each in isolated, interior, leading,
  trailing, and repeated/trim/blocked positions;
- Every 1,048,576 supplementary Unicode scalar value in two contexts;
- 50,000 randomized/malformed UTF-16 names plus null, empty, long input,
  control/RTL/separator-like strings and unchanged object-reference equality;
- Original regex, exact current Java owner and Pattern/native comparator
  output equality with no changed blacklist behavior.

The host JDK 21/Rust 1.99.1 benchmark uses interleaved synthetic filename
batches, warmed and measured with JVM per-thread allocation accounting.
These are not actual device/file names or on-device timings.

| 1,000 synthetic filenames | Median µs/name | p95 µs/name | JVM bytes/name |
|---|---:|---:|---:|
| Exact original regex | 0.452 | 0.837 | 1,180.0 |
| Precompiled same Pattern | 0.255 | 0.468 | 244.0 |
| **Actual Java direct scan** | **0.107** | **0.231** | **30.0** |
| Rust JNI prototype | 0.143 | 0.288 | 15.8 |

Actual Java source extraction is ~4.22× better at median and ~97.5% lower
JVM allocated bytes per synthetic filename (native allocation is not included
in JVM measurement). Java also wins the 20-name batch and Rust JNI median;
therefore **no new Rust runtime path or symbol** is integrated. The benchmark
cannot demonstrate an overall Android startup, rendering, network, or battery
improvement. Actual Android device and APK smoke testing remain separate.
