#!/usr/bin/env python3
"""Validate a C05 marker stream JSONL file against the proposed envelope.

This checks artifact shape and local correlation only. It cannot establish that
markers came from the app, that clock conversion is valid, or that a trace is
complete. Input is synthetic/diagnostic metadata; never include user content.
"""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import Any


REQUIRED = {
    "trace_run_id", "scenario_id", "lane", "event_id", "parent_event_id",
    "owner_label", "account_label", "operation_label", "fixture_label",
    "span_id", "phase", "trace_clock_ns", "process_epoch_id",
}
LANES = {
    "action", "profile_ui", "account", "network", "storage", "playback",
    "file_io", "decoder", "frame", "memory", "lifecycle",
}
PHASES = {"begin", "end", "point", "error"}
OPAQUE = re.compile(r"^[A-Za-z0-9_.:-]+$")
FORBIDDEN_KEYS = re.compile(
    r"(?:dialog|message|phone|username|auth|session|token|password|secret|path)",
    re.IGNORECASE,
)


def fail(line: int, message: str) -> None:
    raise ValueError(f"line {line}: {message}")


def validate(path: Path) -> tuple[int, int]:
    events: list[tuple[int, dict[str, Any]]] = []
    ids: dict[tuple[str, str], int] = {}
    by_identity: dict[tuple[str, str], dict[str, Any]] = {}
    spans: dict[tuple[str, str, str], list[tuple[int, dict[str, Any]]]] = {}
    with path.open(encoding="utf-8") as stream:
        for line_number, raw in enumerate(stream, 1):
            if not raw.strip():
                continue
            try:
                item = json.loads(raw)
            except json.JSONDecodeError as exc:
                fail(line_number, f"invalid JSON ({exc.msg})")
            if not isinstance(item, dict):
                fail(line_number, "event must be a JSON object")
            missing = REQUIRED - item.keys()
            if missing:
                fail(line_number, "missing required fields: " + ", ".join(sorted(missing)))
            for key in item:
                if FORBIDDEN_KEYS.search(key):
                    fail(line_number, f"disallowed sensitive field name: {key}")
            for key in ("trace_run_id", "scenario_id", "event_id", "process_epoch_id"):
                value = item[key]
                if not isinstance(value, str) or not OPAQUE.fullmatch(value):
                    fail(line_number, f"{key} must be a nonempty opaque label")
            for key in ("owner_label", "account_label", "operation_label", "fixture_label"):
                value = item[key]
                if not isinstance(value, str) or not value or any(ch in value for ch in "@/\\"):
                    fail(line_number, f"{key} must be a nonempty privacy-safe label")
            if not isinstance(item["lane"], str) or item["lane"] not in LANES:
                fail(line_number, f"unknown lane {item['lane']!r}")
            if not isinstance(item["phase"], str) or item["phase"] not in PHASES:
                fail(line_number, f"unknown phase {item['phase']!r}")
            if not isinstance(item["parent_event_id"], str) or not item["parent_event_id"]:
                fail(line_number, "parent_event_id must be a nonempty label")
            if (not isinstance(item["trace_clock_ns"], int)
                    or isinstance(item["trace_clock_ns"], bool)
                    or item["trace_clock_ns"] < 0):
                fail(line_number, "trace_clock_ns must be a nonnegative integer")
            if item["parent_event_id"] == item["event_id"]:
                fail(line_number, "event cannot parent itself")
            span_id = item["span_id"]
            if item["phase"] in {"begin", "end"}:
                if not isinstance(span_id, str) or not OPAQUE.fullmatch(span_id):
                    fail(line_number, "begin/end events require a non-null opaque span_id")
                spans.setdefault((item["trace_run_id"], item["process_epoch_id"], span_id), []).append((line_number, item))
            elif span_id is not None and (not isinstance(span_id, str) or not OPAQUE.fullmatch(span_id)):
                fail(line_number, "span_id must be null or a nonempty opaque label")
            elif item["phase"] == "point" and span_id is not None:
                fail(line_number, "point events must have null span_id")
            if "source_clock_ns" in item and item["source_clock_ns"] is not None:
                if (not isinstance(item["source_clock_ns"], int)
                        or isinstance(item["source_clock_ns"], bool)
                        or item["source_clock_ns"] < 0):
                    fail(line_number, "source_clock_ns must be a nonnegative integer or null")
                if not isinstance(item.get("source_clock_kind"), str) or not item["source_clock_kind"]:
                    fail(line_number, "source_clock_kind required when source_clock_ns is present")
            ident = (item["trace_run_id"], item["event_id"])
            if ident in ids:
                fail(line_number, f"duplicate event_id (first seen at line {ids[ident]})")
            ids[ident] = line_number
            by_identity[ident] = item
            events.append((line_number, item))

    for line_number, item in events:
        parent = item["parent_event_id"]
        if parent in {"ROOT", "UNATTRIBUTED"}:
            continue
        parent_key = (item["trace_run_id"], parent)
        if parent_key not in ids:
            fail(line_number, f"parent_event_id {parent!r} not found in trace_run_id")
        parent_event = by_identity[parent_key]
        if parent_event["process_epoch_id"] != item["process_epoch_id"]:
            fail(line_number, "parent crosses process epoch without explicit restart linkage")

    incomplete = 0
    for (run_id, epoch_id, span_id), records in spans.items():
        phases = [item["phase"] for _, item in records]
        if phases.count("begin") > 1 or phases.count("end") > 1:
            fail(records[-1][0], f"span_id {span_id!r} has duplicate begin/end")
        if phases.count("end") and not phases.count("begin"):
            fail(records[-1][0], f"span_id {span_id!r} ends without a begin")
        if not phases.count("end"):
            incomplete += 1
            continue
        begin = next(item for _, item in records if item["phase"] == "begin")
        end = next(item for _, item in records if item["phase"] == "end")
        if end["trace_clock_ns"] < begin["trace_clock_ns"]:
            fail(records[-1][0], f"span_id {span_id!r} ends before it begins")

    if not events:
        raise ValueError("marker stream is empty")
    return len(events), incomplete


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print(f"usage: {Path(argv[0]).name} MARKERS.jsonl", file=sys.stderr)
        return 2
    try:
        count, incomplete = validate(Path(argv[1]))
    except (OSError, ValueError) as exc:
        print(f"C05 marker stream invalid: {exc}", file=sys.stderr)
        return 1
    print(f"C05 marker stream shape/correlation valid: {count} events; incomplete spans={incomplete} (runtime provenance not checked)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
