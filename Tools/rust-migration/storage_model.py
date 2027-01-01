"""Tiny synthetic crash-atomicity model; not an SQLite implementation."""

from dataclasses import dataclass
from typing import Dict, Mapping


@dataclass
class Db:
    revision: int
    rows: Mapping[int, str]


def transaction(db: Db, row_id: int, value: str, crash_before_commit: bool) -> Db:
    staged = dict(db.rows)
    staged[row_id] = value
    if crash_before_commit:
        # Rollback returns an independent snapshot, even when the caller gave
        # us a read-only Mapping implementation.
        return Db(db.revision, dict(db.rows))
    return Db(db.revision + 1, staged)


def apply_async_result(active_account: str, active_generation: int,
                       result_account: str, result_generation: int) -> bool:
    return (active_account, active_generation) == (result_account, result_generation)
