# R4 settings-search qualification

This is a **host-only test and benchmark**, not an Android Rust integration. It reads the original YumiSettingsRegistry search/matching/scoring methods at exact T32 commit c350160e9194215f36eabc895b7c34a916b4791c (Java blob c197ee71e72914efcd6adf5f157c224c4b1a57b1), reconstructs the 20 static registry entries including their production key-prefixed keywords, loads English/Russian/Ukrainian/German labels from committed Android resources, and extracts the current production search algorithm. The fixture adapts only app owner types to synthetic entries. No account, plugin data, settings values, preferences, secrets, server, or device is read.

Run on Linux with the T32 commit available locally, CPython 3, JDK 21+ with JNI headers, native C compiler and pinned Rust 1.99.1:

```sh
bash Tools/rust-migration/settings-search-r4/run.sh            # parity checks
bash Tools/rust-migration/settings-search-r4/run.sh --bench    # also time + allocate
```

Override RUSTC, JAVA, JAVAC and JNI_INCLUDE as needed. Generated Java/C/Rust artifacts are confined to a temporary directory and removed after the run. The source baseline is deliberately pinned; do not silently replace it with the candidate. Corpus fixture definitions are checked against current registry declarations so new settings require an explicit fixture update.

The Java prepared-corpus candidate and Rust matcher/JNI prototype exist only to compare alternatives against the exact oracle. The Rust matcher accepts pre-normalized UTF-16 units, Java-generated tokens and layout variants; it does not implement Java locale or regex rules independently. Neither the candidate cache nor its Rust bridge is linked to Yumigram. The actual app change is a nonpersistent query-scoped Java path with stable score-once ordering, because batched JNI lost to the cached Java path. The benchmark cannot establish Android frame latency or device power consumption.
