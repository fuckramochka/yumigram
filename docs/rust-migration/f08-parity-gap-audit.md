# F08 — bounded search index parity gap audit

## Current evidence

`TMessagesProj/jni/yumi-search-index` is a standalone Rust crate with synthetic inputs. Its current model partitions entries by `account: i32`, stores source `stable_id: i64`, applies per-account LRU capacity, and supports upsert/remove/clear/search. The prototype note records four unit tests. It is not linked into `rust-bundle`, JNI, Gradle, or an Android caller. Those tests establish only the crate model's stated cases; they do not establish Java parity or app behavior.

The backlog requirement is **“Stable search/highlight IDs, capacity/eviction, no cross-account data.”** F06's oracle requires Java-compatible UTF-16 offsets and caller-specific range behavior, while explicitly leaving normalization, locale transforms, and bidi/rendering to separately defined contracts. Neither document supplies an executable differential oracle for F08.

## Parity gaps

| Area | Current prototype | Required evidence before F08 can pass |
|---|---|---|
| Identity and highlights | Returns `stable_id` plus original text; no highlight spans or offsets | Define stable result identity across updates/restarts and emit source-compatible UTF-16 highlight ranges; compare each range to the same Java caller output, including supplementary characters and overlapping/equal ranges where applicable |
| Matching semantics | `trim().to_lowercase()` then substring `contains`; results sorted by signed ID | Freeze the intended Java caller's query tokenization, trimming, case/locale behavior, transliteration, matching fields, ranking and presentation order. Current lowercasing and ID order are prototype choices, not parity evidence |
| Account lifetime | Partition key is only an integer slot; clear is explicit | Bind slot to owner/generation and reject stale writes/results after logout, slot reuse, or account switch; demonstrate no cross-account text, identifiers, or highlights in controlled synthetic multi-account traces |
| Capacity and eviction | Per-account entry count with LRU refresh on matching search and upsert | Specify production capacity from bounded synthetic workload; test replacement, query misses/hits, account cleanup, overflow/tick behavior and deterministic eviction against the intended Java policy |
| Source integration | Isolated crate only | Approved adapter ownership, snapshot/update/remove/clear lifecycle, caller wiring, fallback behavior, and exact candidate-bound receipts. No Android UI or span rendering should migrate as an accidental side effect |

## Source-facing contract still to freeze

The nearest source search implementation inspected is `ProfileActivity.SearchAdapter.search` (`TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java`). It has account ownership (`currentAccount`), a source array whose order drives traversal, per-result availability checks, recent-search persistence, special plugin/FAQ sources, a 300 ms queued search, query cancellation, and stale-query rejection before UI apply. Concrete mismatches with the Rust API are:

- **Match boundaries and conjunction:** Java splits the raw query on literal ASCII spaces and requires every non-empty token to match. For ordinary titles it searches for `" " + token` inside `" " + title.toLowerCase()`, so a token is matched at title start or after a literal space; the Rust prototype does `contains` and can match inside a word. Java also tries a per-token transliteration when the direct token fails. Rust has no transliteration or equivalent token logic.
- **Case and whitespace:** Java lowercases the title with no-argument `String.toLowerCase()` (default locale) but uses the query token as received; Rust trims the whole query and lowercases both indexed text and query using Rust Unicode lowercase. Locale, query normalization, and Unicode edge behavior therefore differ and are not frozen by F06.
- **Result and identity order:** Java traverses `searchArray` in its built order, filters `isSearchResultAvailable(currentAccount, guid)`, then appends FAQ results from a separate ordered array. The Rust prototype iterates a `HashMap` and finally sorts by signed numeric `stable_id`. It does not preserve source order, model FAQ/plugin groups, or check current availability. Numeric sort is deterministic but is not source parity.
- **Highlight range:** Java makes a span from the `index` in the *prefixed, lowercased* temporary title and applies it to the *unprefixed original* title. That observed offset base must be captured exactly in a differential fixture, including non-ASCII case changes and supplementary characters; converting Rust byte indices to UTF-16 alone does not prove parity. `searchTerms`/settings-registry hits and some FAQ outcomes add the original title without a highlight.
- **Async ownership:** Java cancels the queued prior search and rejects a result if its captured query no longer equals `lastSearchString` before UI apply. The Rust API is synchronous and accepts only an integer account partition; it has no query generation, account generation, or stale-result guard. Caller integration must supply and validate those ownership tokens before applying any result.

This is a settings search projection, not proof that the F08 index is intended to replace it; F08 must name the exact caller before borrowing these semantics. The prototype's single `text` field also does not establish which Java fields/search aliases should be indexed. Its capacity policy is independent LRU on matching hits/upserts, whereas Java source has no equivalent bounded index policy, so the desired cache lifetime and eviction semantics need a separate specification rather than presumed parity.

F06 does not settle the full search contract. In particular, its UTF-16 range rules are an input to highlight parity, while search normalization, locale behavior, transliteration, tokenization and result ordering need caller-specific Java fixtures. Do not use `String::to_lowercase` as an assumed Java equivalent.

## Disposition

**PARTIAL / NOT INTEGRATED / NOT VERIFIED.** The bounded account-partition model is a useful isolated candidate. F08 remains open pending a named caller, executable Java differential corpus for matches/order/highlights, owner-generation and slot-reuse proof, justified capacity/eviction receipts, and candidate-bound integration evidence. No test, device, or differential run was performed for this audit; no source code was changed.
