# D08 repeated-cue identity receipt fields

For any Java/Rust differential that includes a line with multiple line cues and enhanced word tags, record:

- input fixture ID and SHA-256;
- cue count and output line indexes belonging to the repeated cue;
- whether `words` is null and its size on each line;
- Java reference identity result (`lineA.words == lineB.words`);
- Rust ownership model/result for the corresponding word lists;
- post-parse mutation probe (append/remove one word through the first line, then record the second line's size/content);
- parsed word fields before and after the probe: `ms`, unclamped/effective repeat time where exposed, text, start index, and end index;
- runtime/toolchain and exact commands, with Java and Rust outputs captured from the same fixture.

Expected source behavior: Java repeated cues share one mutable `ArrayList<Word>`; the current Rust parser clones word values per line. Mark this case **NOT VERIFIED** until a paired receipt exists. If the D08 contract is deliberately limited to read-only consumers, record that scope decision and a source audit showing no mutation of `Line.words`; do not infer identity equivalence from equal values.
