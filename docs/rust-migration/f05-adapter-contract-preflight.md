# F05 adapter contract preflight

**Status: NOT FROZEN / NOT WIRED.** This preflight collects the smallest source-backed contract needed before implementing a Rust list projection. It is a proposal checklist, not evidence that these guards or fallbacks already exist.

## Immutable request

Capture on the current Java/UI owner thread, before dispatch:

- An owner token that distinguishes account slot, active user/session epoch, route instance, and close/replacement generation. Account slot alone is insufficient.
- Route kind and parameters: `dialogsType`, folder, selected filter identity/revision, chooser constraints, and whether the input contains ephemeral/request-peer records.
- A monotonically increasing request revision advanced for projection-relevant list/filter/topic/draft changes and owner close/replacement.
- Bounded copied values for each record: original signed 64-bit dialog/peer identity, row kind/provenance, order inputs (effective draft/message date and relevant pin rank), visible flags, and the exact F04 output inputs. Never pass mutable `TLGen_Dialog`, controller maps, Android views, filters, or callbacks to Rust.
- Any external state the chosen projection actually consumes (for example topic-loaded/unread values) as copied values with an associated revision. Keep unrelated cell-only state in Java.

The envelope is intentionally narrower than the full source inventory in `f05-snapshot-source-crosswalk.md`; freeze the precise fields against Java oracle vectors first.

## Result and apply guard

Return a bounded immutable result containing:

- The complete echoed owner/route/request envelope.
- Ordered rows with explicit row kind, original source identity (or explicit synthetic provenance), displayed flags, and click-target identity. Position is never identity.
- A deterministic status and validation errors for unknown/duplicate identities, invalid rows, or exceeded input/output bounds. A partial result must never be applied.

Before applying, the Java UI owner checks that every echoed token and route/filter revision still matches, the owner is live, and the result is structurally valid. Apply the full list atomically on the UI thread. Click dispatch resolves through the preserved source identity and current route; it does not trust an old position. Stale, rejected, or malformed results are discarded without touching UI state.

## Source-backed lifecycle gap in the current adapter

`DialogsAdapter.updateList()` (`TMessagesProj/src/main/java/org/telegram/ui/Adapters/DialogsAdapter.java`) can calculate a `DiffUtil` result on `Utilities.searchQueue` when the list is large and private-background updates are enabled. Its UI callback accepts the result when the shared boolean `isCalculatingDiff` is true. `notifyDataSetChanged()` sets that boolean false, but a later `updateList()` can set it true again before the earlier callback returns. The earlier callback then has no request-generation comparison to distinguish its result from the newer calculation. The anonymous `DiffUtil.Callback` also reads the adapter field `oldItems`, which a later calculation replaces.

This is a source-level stale-work/identity gap, not evidence that the race was reproduced. Any future off-thread adapter must capture immutable old/new inputs per request and compare a monotonically increasing adapter-owner generation at apply time; a boolean busy flag is insufficient. Existing synchronous default behavior and feature path remain the reference until a controlled Java reproduction and candidate differential establish exact handling.

## Legacy behavior and fallback evidence

- Java remains the default and authoritative implementation until a selector contract is approved.
- Record one Java oracle corpus with ordered row kind, identity, enabled/click target, displayed pinned/forum flags, and representative source-order cases. Include equal date/pin ties, filter pins, draft dates, synthetic/header/empty/archive/chooser/community rows, hidden-by-undo, and account/route replacement.
- Run the same frozen inputs through Java and Rust and compare canonical ordered output. The existing adapter's `stableId` is not proof of RecyclerView stable-ID behavior (`setHasStableIds(true)` is commented); `ItemInternal` equality and content checks also do not define a reliable cross-generation identity contract.
- Prove disabled/unsupported Rust, ordinary recoverable candidate error, invalid output, timeout/cancellation, and stale owner behavior. Fallback may use Java only with the unchanged replayable snapshot and a still-live matching token; discard candidate partial output first. Fatal process abort cannot fall back in-process.
- F09 execution must bind clicks, close/reopen, account replacement, query cancellation, fallback, and bounds receipts to the exact same candidate APK identity. Current F09 scenarios are all **NOT RUN**; this is not an integrated backend or device result.

## Freeze gate

F05 can leave preflight only after the Java owner approves the input/output schema, one writer owns token advancement, parity vectors pass, and A07 selector/fallback rules are defined. Then proceed to adapter integration and F09 device validation. Until those gates have evidence, keep the Java list path authoritative.
