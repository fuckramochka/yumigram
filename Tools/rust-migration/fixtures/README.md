# Synthetic dialog fixtures

`dialogs.json` is a deterministic, hand-authored synthetic corpus for F02. It contains no account export, message text, credentials or production identifiers. IDs, dates and counters are invented.

The cases cover private/user, basic group, channel, archived folder, pinned order, draft-newer-than-message sorting, equal-date ties, unread mark, forum topic unread and mono-forum mention behavior. Filter examples capture exclude-read/exclude-archived and always/never overrides. Treat `expected_include` as a fixture intent that must still be compared against the Java oracle; it is not a claim that the current tests already verify those results.

Fields are deliberately projection-level. They are not serialized Telegram TL constructors and do not replace protocol fixtures. Keep IDs signed 64-bit when consuming them. When adding a Rust/Java oracle, preserve the comparator's unspecified equal-date tie order instead of asserting an invented key.

## C03 seeded corpus

Run `python3 Tools/rust-migration/fixtures/generate_c03.py` to regenerate
`c03-small.json` (128 records per domain) with the fixed seed `0x59554d49`.
Override with `--seed 123 --count 1000 --output /tmp/corpus.json`. The output
contains invented dialog, music and text records, including multilingual,
emoji, bidi and multiline text; no account or production data is used. JSON
serialization is stable for the same Python implementation and arguments. The
fixture is input data only: expected projections must come from the Java oracle,
not from assumptions in this generator.

## I04 reducer event traces

`reducer-events.json` contains six hand-authored, deterministic synthetic traces for candidate reducer behavior: ordered/duplicate events, a future revision held until its gap is filled, an unresolved gap, stale owner generations and cross-account events, cancellation of a pending intent, and cancellation after an intent is no longer pending. It has no real account data and models no DB or network writes.

The expected outcomes are a **candidate contract for tests**, not evidence of current Java behavior. Before I05 uses these as parity requirements, derive matching traces from the Java reference, settle the exact out-of-order buffering and cancellation rules, and add a differential runner. Reducers return effect intents only; the existing owner remains responsible for executing effects.
