# F07 Java range guard differential receipt

The exact two guard/clamp loops in `MessageObject.java` match byte-for-byte.
`Tools/rust-migration/check_f07_java_range_parity.py` extracts the guard, runs
it on synthetic entity ranges in a JVM, and compares retained/skip outcome,
signed end and post-clamp length with the existing Rust F07 API.

Tested against source base `95edd4fe34b30ccc1e70583fba4dc9f607b48f76` with
Java source/target 17 and official Rust 1.99.1; **102,028 exact outputs match**.
Includes integer-boundary overflow and code-unit coordinates; actual Java
String.length and Rust UTF-16 count agree for supplementary and combining
fixtures. Command:

    python Tools/rust-migration/check_f07_java_range_parity.py

This closes only the isolated range-guard differential gap. Entity sorting,
shared mutation/list identity beyond the guard, concrete span application,
Android shaping/locale, wire offsets and device performance are not verified.
Do not add per-entity JNI calls or activate this helper in production: this
tiny arithmetic kernel alone is not evidence of a measured hot path. F07
remains partial and the Java path authoritative.
