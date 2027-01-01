# Exact duration/count display qualification

This standalone host test extracts the fixed-locale integer display methods
from exact T32 `c350160e9194215f36eabc895b7c34a916b4791c`
(AndroidUtilities Java blob `a647acc3f979a871a41b2ac690b3a7af233af34f`)
and the actual current Java owner. Synthetic integer durations/counters only;
no media, account, message, or playback state is accessed.

On Linux with the T32 commit in local history, Python 3, JDK 21+ with JNI headers,
a C compiler and pinned Rust 1.99.1:

```sh
bash Tools/rust-migration/duration-r6/run.sh           # exact parity
bash Tools/rust-migration/duration-r6/run.sh --bench   # also host measurements
```

Override `JAVA`, `JAVAC`, `RUSTC`, `JNI_INCLUDE` when necessary. All generated
artifacts are temporary. A Rust/JNI prototype is included solely for comparative
testing; it is not integrated in Android. Existing locale-sensitive file-size
or float formatting, time calculation and playback behavior are unchanged.
