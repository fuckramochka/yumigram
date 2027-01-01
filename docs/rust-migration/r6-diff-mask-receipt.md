# R6 — exact diff highlighting mask, Java bulk improvement wins JNI

**Disposition: ordinary Java algorithm-only improvement for immutable
text; keep isolated Rust candidate as evidence, no application native
wiring.** No overall preview/device frame-rate/RAM/battery claim.

## Actual owner and exact change

`ArticleViewer.highlightDiff` creates a `SpannableString` from each diff
chunk, installs marker spans, and calls
`CodeHighlighting.highlightMasked(diffText, MarkdownParser.maskDiff(diffText), ...)`.
The existing `MarkdownParser.maskDiff(CharSequence)` scans each UTF-16
code unit twice (line detection then char assignment) before handing the
masked string to syntax highlighting. Diff chunks may be tens of thousands
of UTF-16 units. The algorithm blanks meta lines entirely and blanks the
first marker unit of code/context lines, preserving exact text length and
newlines for syntax-to-original span offsets.

`TMessagesProj/src/main/java/org/telegram/ui/Components/MarkdownParser.java`
adds an ordinary safe bulk route only for immutable String or exact
Android SpannableString (the actual diff caller; text immutable even
though spans can change). Copy to char[] in bulk, find line breaks via
String.indexOf, fill meta ranges with Arrays.fill, replace marker only
on nonempty nonmeta lines, and construct new String. All original
`getDiffLineType` cases, UTF-16 code unit offsets, unpaired surrogates,
newline and CRLF handling are unchanged. Arbitrary/custom/mutable
CharSequence retains the exact original loop, with no toString call.
Null retains original failure behavior. No parser ownership, markdown
semantics, language, code-highlight span application or display changes.

Isolated Rust candidate `Tools/rust-migration/r6-diff-mask/diff_mask.rs`
uses a caller-owned bounded UTF-16 output buffer (<=65,536 units).
Test-only host JNI adapter returns String from UTF-16 without normalizing
surrogates. Rust is faster than old source but **slower than Java bulk**
on observed full mask workload, so do not add native ABI/module/CMake/
R8/build steps for this candidate. The ordinary Java change is a measured
better algorithm, not a native migration.

## Exact source and test receipts

```sh
PYTHONDONTWRITEBYTECODE=1 python Tools/rust-migration/r6-diff-mask/check_diff_mask.py
```

Pinned source `f04ace45b68add2621f5ff475fdb7a090ba56f4c`.
Exact original constants/getDiffLineType/maskDiff method block
SHA256 `4214840ae550cd885d36c8d2b8443957cca0f6a7563e682a6c91b8faa7efc719`.
Harness extracts actual old and modified methods, mechanically checks
that original fallback block is unchanged; API36 scoped JDK21 source/
target17 compile using immutable text fixture of Android SpannableString
behavior. Actual Android SpannableString rendering/runtime untouched;
fixture does not claim Android execution.

464,606 exact Java old→new String and immutable SpannableString
fixture checks, custom mutable CharSequence fallback, Rust JNI
complete UTF-16 result and length/offset assertions. Exhaustive 65,536
individual units, curated combinations of CR/LF, plus/minus, meta,
surrogates, blank lines, 24k seeded random cases, very long lines and
native bound boundaries. Arbitrary custom CharSequence whose toString
does not reflect charAt is explicitly tested on fallback. Two pure Rust
unit tests passed; standalone Rust rlib builds passed Android arm64,
ARMv7, x86, x86_64 pinned Rust1.99.1. Test-only Rust not linked/selected
in actual Android app.

## Host complete-path benchmark

Linux host JDK21, synthetic immutable SpannableString fixture, actual
old and new Java mask source, real host Rust JNI adapter, 4 warmups and
15 round-robin observations each, shared-host concurrent work. Timing is
mask only including Java result construction/JNI, **not** subsequent
syntax highlighting, UI layout or rendered frame. Java thread
allocation excludes native heap/copies.

| Fixture | Legacy median / p95 µs | Bulk Java median / p95 µs | Rust JNI median / p95 µs |
|---|---:|---:|---:|
| Short | 0.93 / 1.73 | 0.10 / 1.04 | 0.31 / 0.66 |
| 4k chunk | 93.93 / 113.39 | 5.89 / 8.59 | 7.77 / 15.33 |
| 40k chunk | 746.49 / 978.48 | 24.63 / 125.26 | 77.09 / 143.88 |
| Meta-heavy | 430.18 / 615.71 | 19.64 / 110.48 | 79.97 / 89.72 |
| One long line | 953.17 / 1187.84 | 22.64 / 132.38 | 129.85 / 261.09 |

Java thread allocated bytes/call old vs bulk Java were identical on
fixtures (same char[] + String result). Native returns smaller Java-only
allocation but introduces native output and JNI input conversion;
does not establish lower total RAM.

Bulk Java is consistently faster than native for measured complete mask
path; host medians are evidence supporting algorithm choice, not a
device speedup guarantee. Ordinary Java semantics exact for supported
immutable types, legacy fallback preserved for every other sequence.
No new Android native bridge or default JNI selection.
