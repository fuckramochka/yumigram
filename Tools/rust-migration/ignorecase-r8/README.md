# R8 case-insensitive display matching qualification

Host-only exact differential of the single two-argument
`AndroidUtilities.indexOfIgnoreCase` from T32
`c350160e9194215f36eabc895b7c34a916b4791c`, original AndroidUtilities Java blob
`a647acc3f979a871a41b2ac690b3a7af233af34f`, and actual current production
method. The fixture uses only synthetic titles, arbitrary UTF-16 and repeated
prefix strings, never real usernames, messages, account or sticker data.
There is no `fromIndex` overload to change. Native comparison takes Java-
folded UTF-16 arrays; it does not independently reconstruct a Unicode case
mapping table.

On Linux with T32 history available, JDK 21+ with JNI headers, Python 3,
native C compiler and pinned Rust 1.99.1:

```sh
bash Tools/rust-migration/ignorecase-r8/run.sh            # parity only
bash Tools/rust-migration/ignorecase-r8/run.sh --bench    # parity + benchmarks
```

Override `JAVA`, `JAVAC`, `RUSTC`, `JNI_INCLUDE` as needed. All generated code
and binaries are temporary. The comparator variants and Rust JNI are test-only.
The production owner remains Java and does not retain a query or user-text cache.
