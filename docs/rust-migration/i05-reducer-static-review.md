# I05 — reducer static review

**Scope:** read-only review of `Tools/rust-migration/i05-reducer/src/lib.rs` against the six synthetic I04 traces and the production-owner crosswalk in `i07-effect-owner-crosswalk.md`. No tests were run. This is not Java parity evidence.

## Concrete candidate behaviors to resolve

1. **Two different events can claim one held revision, and one disappears silently.** `held` is a `BTreeMap<u64, Event>`; `entry(event.revision).or_insert(event)` keeps the first event and drops a later event at the same revision. The caller still sees that later event ID in `Report.held`, while no conflict/ignored result says it was dropped. It is neither in `seen` nor in `held`, so it can be submitted again. I04 does not cover competing events for one revision. A differential contract must define reject/replace/queue behavior and expose the outcome.

2. **Changing the public owner state does not revalidate held work.** `Reducer.state` and its owner fields are public, while `held` is private. A future event is checked against the owner when first received, but draining calls `apply_contiguous` directly without checking account or generation again. If a caller mutates `state.owner_generation` or `owner_account` between batches, a previously held old-owner event can be applied after a new-owner revision fills the gap. Production does not yet expose the generation contract required to decide the correct behavior; the candidate API should avoid making owner changes possible without clearing/revalidating held events.

3. **Revision increment can overflow.** Both `self.state.revision + 1` calculations use plain `u64` addition. At `u64::MAX`, debug builds can panic and release builds may wrap, depending on overflow settings. No boundary case or error policy is defined. This is separate from the source gap: production revision semantics have not been established.

4. **A failed cancellation is simultaneously reported as applied and ignored.** `CancelIntent` always advances revision, inserts the event ID into `seen`, and appends it to `Report.applied`; when the ID is absent it also appends `IntentNotPending` to `Report.ignored`. I04-06 expects state revision advancement plus an ignored reason, but the fixture does not specify whether that event is also “applied.” The report contract needs to make this mixed outcome explicit or choose one classification.

5. **Intent identity semantics are incomplete.** `EmitIntent` appends without checking duplicate intent IDs. `CancelIntent` removes every matching ID via `retain`, not a single item. The current I04 sample uses one unique intent, so it does not settle whether IDs are unique, duplicate emission is legal, or cancellation is one/all. There is no production intent kind or executor mapping in the I07 crosswalk.

## Production boundary

The I04 fixtures define candidate-only revision, dedupe, buffering, generation, count/flag, and intent rules. The I07 crosswalk identifies integer account slots and existing Java owner APIs, but no production revision/event-ID protocol, monotonic session generation, matching state domain, or executor for the synthetic `refresh_projection` intent. `MessagesStorage` remains the observed SQLite writer/queue; this reducer does not call it and does not prove transactional or restart behavior.

The Rust unit cases do not read `reducer-events.json`. All six JSON traces remain hand-authored, unbound candidate expectations without Java output. Do not treat these implementation details as compatibility requirements until a real owner and oracle establish them.

## Source references

- `Tools/rust-migration/i05-reducer/src/lib.rs`: `Reducer::apply_batch`, `apply_contiguous`, `State`, `Intent`, and `Report`.
- `Tools/rust-migration/fixtures/reducer-events.json`: I04-01 through I04-06.
- `docs/rust-migration/i04-trace-fixture-source-audit.md`.
- `docs/rust-migration/i07-effect-owner-crosswalk.md`.
