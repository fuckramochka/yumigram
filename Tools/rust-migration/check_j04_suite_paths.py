#!/usr/bin/env python3
"""Inventory J04 suite entry points without executing suites or builds."""

from __future__ import annotations

import argparse
from pathlib import Path


# Paths are kept explicit so this script can be reviewed against
# docs/rust-migration/j04-suite-owner-gate.md. A directory entry means that
# the suite exists as a source area; it does not assert a runnable command.
SUITES: tuple[tuple[str, tuple[str, ...]], ...] = (
    ("host harness", ("Tools/run_host_checks.sh",)),
    ("player library", ("Tools/player-tests/run-library.sh", "Tools/player-tests/run.sh")),
    ("profile/Yumior", ("Tools/profile-tests/run.sh",)),
    ("media stability", ("Tools/media-stability-tests/README.md",)),
    ("updater host and delta", ("Tools/updater-tests/run.sh", "Tools/updater-tests/run-delta.sh")),
    ("updater Android handoff", ("Tools/updater-tests/run-android-handoff.sh",)),
    ("plugin compatibility", ("Tools/plugin-tests", "plugins-pysdk/tools/check_engine_contract.py")),
    ("Android instrumentation source", ("TMessagesProj_AppTests",)),
    ("Android smoke", ("Tools/android-smoke/run.sh",)),
    ("Rust host candidates", (
        "TMessagesProj/jni/yumi-core/Cargo.toml",
        "TMessagesProj/jni/yumi-search-index/Cargo.toml",
        "Tools/rust-migration/f07-text/Cargo.toml",
        "Tools/rust-migration/i05-reducer/Cargo.toml",
    )),
    ("Gradle wrapper and settings", ("gradlew", "settings.gradle")),
)


def inspect(root: Path) -> list[tuple[str, str, bool]]:
    rows: list[tuple[str, str, bool]] = []
    for suite, paths in SUITES:
        for relative in paths:
            rows.append((suite, relative, (root / relative).exists()))
    return rows


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--root",
        type=Path,
        default=Path(__file__).resolve().parents[2],
        help="repository root (defaults to the parent checkout)",
    )
    args = parser.parse_args()
    root = args.root.resolve()
    rows = inspect(root)
    print(f"J04 static path inventory: {root}")
    print("No suite, test, Gradle task, or build is executed.")
    for suite, relative, present in rows:
        print(f"{'PRESENT' if present else 'MISSING':7}  {suite}: {relative}")
    missing = sum(not present for _, _, present in rows)
    print(f"Summary: {len(rows) - missing}/{len(rows)} paths present; path presence is not execution evidence.")
    return 1 if missing else 0


if __name__ == "__main__":
    raise SystemExit(main())
