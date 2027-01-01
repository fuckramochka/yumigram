# Fixed-locale short counter display qualification

Host-only comparison of the exact T32 `LocaleController.formatShortNumber`
and `AndroidUtilities.formatWholeNumber` with the current production owners.
T32 commit `c350160e9194215f36eabc895b7c34a916b4791c` must be available in local
Git history. Exact LocaleController blob `559fa8e82e420869934a2668ac762b0916fa14f0`
and AndroidUtilities blob `a647acc3f979a871a41b2ac690b3a7af233af34f` are checked.
The whole-number baseline and candidate both use the same current, previously
qualified `formatCount` owner so the measurement isolates the new change.

On Linux with Python 3, JDK 21+ with JNI headers, native C compiler and pinned
Rust 1.99.1:

```sh
bash Tools/rust-migration/short-number-r7/run.sh           # exact parity
bash Tools/rust-migration/short-number-r7/run.sh --bench   # also host benchmark
```

Override `JAVA`, `JAVAC`, `RUSTC`, `JNI_INCLUDE` as needed. All generated files
are temporary. Test inputs are synthetic integers and synthetic suffix array
mutations only; no account, real message, subscription or profile data is
read. The native short-counter/JNI comparator is test-only, never part of the
Android app. Floating format behavior in `formatWholeNumber` is required to
match the original source byte-for-byte except the pure `%s%s` concat branch.
