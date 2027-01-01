# D06 Rust candidate static review

Read-only review of `yumi-core/src/music_index.rs` against the Java helper and D01/D06 notes. No tests or code were changed.

## Concrete parity risks

- **Whitespace trimming differs.** Rust `raw_query.trim()` removes Unicode whitespace; Java `String.trim()` removes leading/trailing code units up to U+0020. A query padded with NBSP or EM SPACE is therefore normalized differently before matching. See Rust `project` and Java `MusicLibraryFilter.project`.
- **Sort comparison is a different algorithm.** Rust lowercases whole Unicode strings and compares the results; Java sorts with `String.CASE_INSENSITIVE_ORDER`, which compares case-insensitive UTF-16 characters. Existing candidate comments acknowledge this approximation. Non-ASCII ordering needs a shared oracle; no evidence here establishes equivalence.
- **Snapshot category is not encoded in the type.** `snapshot` clears album metadata unless called with `ALBUMS`, while `project` independently accepts a category and may search album text for `ALBUMS`. If callers pass mismatched categories, album searches silently miss data. The current Java API has the same caller obligation; the current dialog resnapshots after tab loads, but this Rust API does not enforce it.
- **No explicit size/error contract.** The API accepts unbounded input vectors and query strings, builds per-row formatted strings, and returns an unbounded `Vec<Row<T>>`. It has no typed error or size limit despite the D06 bounded-input gate. A future bridge must bound both input and output before crossing FFI.
- **Group counts use `usize`, Java uses signed `int`.** This is not a practical divergence for current UI-sized inputs, but there is no declared bound that rules out overflow/representation mismatch at a bridge boundary.

## Confirmed matching structure

For ordinary text with matching snapshot/project categories, the reviewed code follows the documented broad shape: title+author substring filtering (album text only for Albums), first-seen group order/counts, exact group selection, and Downloads filtering by the captured flag. This is source inspection only and does not establish Java/Rust differential parity, click identity, Android row behavior, or performance.
