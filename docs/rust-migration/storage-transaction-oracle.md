# I06 — synthetic storage transaction oracle (candidate only)

`Tools/rust-migration/fixtures/storage-transactions.json` records five synthetic cases: crash before SQLite commit, crash after commit before acknowledgement, a crash between preferences and database restore work, stale async results after account switch, and reopen after process death. No real database or account data is used.

`Tools/rust-migration/storage_model.py` is deliberately a tiny model, not a SQLite emulator and not an implementation of `MessagesStorage`. Its four tests only check candidate expectations for transaction visibility and account-generation gating. It must not be used to claim production crash atomicity or that cross-store restore is atomic.

Known source constraints from A05: `MessagesStorage` is the single authoritative SQLite writer, uses schema version 188 and WAL; restore spans multiple stores without a demonstrated shared transaction. The Java owners and test-only synthetic fixtures remain the oracle. Before calling I06 done, add exact mapping from these candidates to real owner operations and run them against isolated temporary SQLite/preferences fixtures with forced termination at every durable boundary. Verify retry idempotence, reopen, downgrade, and account-slot reuse. No schema reset or app storage changes belong in this work.
