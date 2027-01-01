# R5 transliteration qualification

Run the exact frozen T32 owner and current production locale transliteration
implementation, using synthetic text only. No contacts, messages, profile
names, account state, or actual device settings are accessed. T32 commit
`c350160e9194215f36eabc895b7c34a916b4791c`, LocaleController Java blob
`559fa8e82e420869934a2668ac762b0916fa14f0`, is required locally. The original
488 common + 33 Russian map entries (including the multi-unit `i\u0307` key)
are extracted rather than recreated manually.

With CPython 3, JDK 21+ and its JNI headers, a native C compiler, and Rust
1.99.1 on x86_64 Linux:

```sh
bash Tools/rust-migration/translit-r5/run.sh            # parity
bash Tools/rust-migration/translit-r5/run.sh --bench    # parity + host benchmark
```

Override `JAVA`, `JAVAC`, `RUSTC`, `JNI_INCLUDE` as needed. All generated code
and binaries are temporary. The production algorithm is extracted directly
from the working `LocaleController.java`. We also generate an immutable sparse
Java lookup and a test-only Rust/JNI matcher from the original map literals.
They are comparators, not Android runtime dependencies. The immutable versions
would stop honoring mutable private-map plugin changes, so they were not
selected despite being faster in the synthetic benchmark. The chosen owner
retains the authoritative mutable HashMaps and original custom-map fallback.
