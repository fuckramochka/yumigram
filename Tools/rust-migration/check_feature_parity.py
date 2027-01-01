#!/usr/bin/env python3
"""Static structural checks for FEATURE_PARITY.csv (no completeness claim)."""

from __future__ import annotations

import csv
import sys
from pathlib import Path


EXPECTED_HEADER = [
    "id",
    "area",
    "route/action",
    "source symbol/path",
    "observable contract",
    "dependencies",
    "fixture/oracle",
    "checkpoint",
    "backend",
    "status",
    "evidence",
    "owner",
    "known baseline defect",
]
ALLOWED_STATUSES = {
    "NOT INVENTORIED",
    "NOT VERIFIED",
    "BLOCKED",
    "PASS",
    "BASELINE DEFECT",
}


def check(path: Path) -> list[str]:
    errors: list[str] = []
    with path.open("r", encoding="utf-8-sig", newline="") as stream:
        reader = csv.DictReader(stream)
        if reader.fieldnames != EXPECTED_HEADER:
            errors.append(
                f"header mismatch: expected {EXPECTED_HEADER!r}, got {reader.fieldnames!r}"
            )
            return errors

        seen: dict[str, int] = {}
        for line, row in enumerate(reader, start=2):
            # DictReader stores fields beyond the header under the None key;
            # without this check a row with an extra comma could pass because
            # those unheaded cells are otherwise invisible to the loop below.
            if None in row:
                errors.append(f"line {line}: too many CSV fields ({len(row[None])} extra)")

            feature_id = (row.get("id") or "").strip()
            if not feature_id:
                errors.append(f"line {line}: empty id")
            elif feature_id in seen:
                errors.append(
                    f"line {line}: duplicate id {feature_id!r} (first at line {seen[feature_id]})"
                )
            else:
                seen[feature_id] = line

            status = (row.get("status") or "").strip()
            if status not in ALLOWED_STATUSES:
                errors.append(
                    f"line {line}: invalid status {status!r}; expected one of "
                    + ", ".join(sorted(ALLOWED_STATUSES))
                )

            if status in {"PASS", "BASELINE DEFECT"} and not (row.get("evidence") or "").strip():
                errors.append(
                    f"line {line}: {status} row {feature_id!r} has empty evidence"
                )

            for column in EXPECTED_HEADER[1:]:
                if not (row.get(column) or "").strip():
                    errors.append(f"line {line}: empty required field {column!r}")

    if not seen:
        errors.append("no feature rows")
    return errors


def main(argv: list[str]) -> int:
    path = Path(argv[1]) if len(argv) > 1 else Path("FEATURE_PARITY.csv")
    errors = check(path)
    if errors:
        print("FEATURE_PARITY structural errors:")
        print("\n".join(f"- {error}" for error in errors))
        return 1
    print(f"FEATURE_PARITY structure OK: {path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
