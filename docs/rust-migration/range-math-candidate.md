# G04 — pure range math candidate

Added `range_math.rs` to isolated `yumi-core`. It covers three arithmetic rules visible in `FileStreamLoadOperation`: document/request byte budget at open, capping one read by remaining bytes, and remaining bytes after the finalized-file switch. Invalid open positions return `None`; file and requested budgets use saturating subtraction at the pure boundary.

Validation: `cargo test --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml` passed **14/14** crate tests, including four range tests and the existing geometry/LRC/music/waveform tests.

This is not wired into FileStreamLoadOperation or JNI. It does not model downloaded-range availability, operation replacement, locking, wakeups, missing-file timeout, or IO errors. No Java differential harness ran; Java is unavailable in this environment. Review the saturating subtraction mapping against the full call sequence before any integration, especially requested-length accounting after bytes have already transferred.
