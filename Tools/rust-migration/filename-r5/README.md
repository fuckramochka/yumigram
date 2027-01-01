# R5 filename sanitizer qualification

Host-only exact differential and benchmark. The authoritative original
`FileLoader.fixFileName` is extracted from T32 commit
`c350160e9194215f36eabc895b7c34a916b4791c` (FileLoader Java blob
`b1d54ae325cabfb29e4fa771f1c650a76fc00ce0`), and the candidate is extracted
from the actual current production method and its private char predicate.
Test names and paths are strictly synthetic strings; the fixture never uses
them to access files, accounts, messages or network.

On Linux with JDK 21+ including JNI headers, C compiler, CPython 3 and pinned
Rust 1.99.1, with T32 available in Git history:

```sh
bash Tools/rust-migration/filename-r5/run.sh            # exhaustive parity
bash Tools/rust-migration/filename-r5/run.sh --bench    # also host measurements
```

Override `JAVA`, `JAVAC`, `RUSTC`, `JNI_INCLUDE` as necessary. The generated
regex oracle and precompiled-pattern comparator, production direct scan and
Rust JNI comparator run only on synthetic in-memory UTF-16 strings. Rust is
not linked to the app by this experiment. The sanitizer's exact blocked set
and `String.trim()` ordering are compatibility/security invariants; no path
validation behavior is added or removed.
