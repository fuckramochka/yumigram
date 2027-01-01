# F02 fixture source audit

**Disposition: PARTIAL — synthetic dialog input exists; F02 acceptance is not met.** This is a source/data inventory, not a Java oracle run.

## What exists

`Tools/rust-migration/fixtures/dialogs.json` (`yumigram.dialog-fixtures.v1`) has 10 hand-authored synthetic dialog projections and four `filter_cases`. It covers user/basic group/channel/megagroup/monoforum kinds, archive folder membership, pin positions, draft-vs-message dates, equal-date ties, unread counters/mark, forum topic unread counters and four filter-override examples. IDs and timestamps are declared invented. The fixture README correctly says `expected_include` is intent only and must be compared with Java.

The separate seeded C03 generator emits 128 dialog records plus music and text records. Its text data includes multilingual/emoji/bidi/multiline strings and synthetic mention entities. That establishes reusable synthetic input coverage, not F02-specific long message histories or expected chat-list projections.

## Gap against F02

Backlog F02 requires a chat fixture library with long history, emoji, bidi, links and mentions. `dialogs.json` has no message/history array, text, URL/entity spans, mention targets, locale, or render metadata. Its ten rows describe list-level counters/flags, not serialized Telegram TL constructors. The C03 text records do not connect those strings/entities to a dialog, message history, or list projection.

The JSON has no Java-derived expected output. `expected_include` lists only membership IDs; it does not record ordered rows, comparator outcomes, unread/mention presentation, folder/filter row projection, identities, or topic loading state. Equal-date rows deliberately leave their order unspecified. The forum fixtures model a few dimensions, not server/TL or every topic rule. The source inventory additionally calls out encrypted/folder/community cases and account replacement/stable-ID behavior; those are absent from this 10-row fixture.

## Required next evidence

1. Add deterministic, synthetic-only history cases attached to dialogs, including long history and message bodies with emoji, bidi, links, and mention entities; record UTF-16 entity ranges where relevant.
2. Include projection edge cases from F01: encrypted/folder/community rows, forum before/after topic load, custom-filter pins, kept-open unread and account replacement, while preserving unspecified Java tie behavior.
3. Run each fixture through the existing Java reference and store exact expected membership/order/flags with source/build identity. Until that differential output exists, keep every expected result labeled candidate intent.

No Java tests, generator runs, or device checks were performed for this audit.
