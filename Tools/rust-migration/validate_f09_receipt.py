#!/usr/bin/env python3
"""Static validator for populated F09 JSON receipts.

This checks field shape and identity binding only. It cannot establish that an
APK/device run happened or that the referenced files contain valid evidence.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from pathlib import Path
from typing import Any


SCENARIOS = {f"F09-{n:02d}" for n in range(1, 9)}
EVENT_KINDS = {
    "submit", "apply", "render", "click", "accessibility", "fallback",
    "reject", "lifecycle",
}
DISPOSITIONS = {
    "applied", "rejected_stale", "rejected_owner", "fallback_java", "no_op", "error",
}
MATCHES = {"pass", "fail", "not_run"}
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")
TODO_VALUES = {"TODO", "NOT_RECORDED", "NOT_AVAILABLE", ""}

ENVELOPE_FIELDS = (
    "run_id", "scenario_id", "apk_sha256", "build_variant",
    "device_fingerprint_api_abi", "fixture_sha256",
    "java_oracle_output_sha256", "backend_flags", "account_slot_alias",
    "session_epoch", "route_kind_and_params", "source_revision",
    "filter_revision", "request_generation", "query_revision",
)
OBSERVATION_FIELDS = (
    "event_id", "event_kind", "monotonic_time_ns", "request_generation",
    "session_epoch", "route_key", "source_revision", "filter_revision",
    "query_revision", "source_row_kind", "source_row_key", "source_row_id",
    "projected_row_key", "row_ordinal", "enabled_and_clickable",
    "display_state", "highlight_spans_utf16", "visible_accessibility",
    "click_target_kind", "click_target_key", "click_dispatched",
    "click_result_key", "result_disposition", "semantic_match", "evidence_refs",
)


def populated(value: Any) -> bool:
    # Envelope values such as backend_flags may be JSON arrays/objects; set
    # membership on those raises TypeError. Placeholder matching applies only
    # to strings, while any other non-null JSON value remains populated.
    return value is not None and not (isinstance(value, str) and value in TODO_VALUES)


def validate(path: Path) -> list[str]:
    errors: list[str] = []
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        return [f"cannot read valid JSON: {exc}"]
    if not isinstance(data, dict):
        return ["root must be an object"]

    for key in ENVELOPE_FIELDS:
        if key not in data or not populated(data[key]):
            errors.append(f"missing or placeholder envelope field: {key}")
    scenario_id = data.get("scenario_id")
    if not isinstance(scenario_id, str) or scenario_id not in SCENARIOS:
        errors.append("scenario_id must be F09-01 through F09-08")
    for key in ("apk_sha256", "fixture_sha256", "java_oracle_output_sha256"):
        value = data.get(key)
        if populated(value) and (not isinstance(value, str) or not SHA256_RE.fullmatch(value)):
            errors.append(f"{key} must be a lowercase 64-character SHA-256")
    if data.get("account_slot_alias") != "synthetic-only":
        errors.append("account_slot_alias must be the literal synthetic-only marker")

    observations = data.get("observations")
    if not isinstance(observations, list) or not observations:
        return errors + ["observations must be a non-empty array"]

    event_ids: set[str] = set()
    for index, row in enumerate(observations):
        prefix = f"observations[{index}]"
        if not isinstance(row, dict):
            errors.append(f"{prefix} must be an object")
            continue
        # Root observations have no parent, but the receipt schema still
        # requires an explicit null so omission cannot hide a broken chain.
        if "parent_event_id" not in row:
            errors.append(f"{prefix} missing field: parent_event_id")
        elif row["parent_event_id"] is not None and (
            not isinstance(row["parent_event_id"], str) or not row["parent_event_id"].strip()
        ):
            errors.append(f"{prefix}.parent_event_id must be null or a non-empty event ID")
        for key in OBSERVATION_FIELDS:
            if key not in row or not populated(row[key]):
                errors.append(f"{prefix} missing or placeholder field: {key}")
        event_id = row.get("event_id")
        if isinstance(event_id, str):
            if event_id in event_ids:
                errors.append(f"{prefix} duplicates event_id {event_id!r}")
            event_ids.add(event_id)
        event_kind = row.get("event_kind")
        if not isinstance(event_kind, str) or event_kind not in EVENT_KINDS:
            errors.append(f"{prefix}.event_kind is unsupported")
        disposition = row.get("result_disposition")
        if not isinstance(disposition, str) or disposition not in DISPOSITIONS:
            errors.append(f"{prefix}.result_disposition is unsupported")
        semantic_match = row.get("semantic_match")
        if not isinstance(semantic_match, str) or semantic_match not in MATCHES:
            errors.append(f"{prefix}.semantic_match is unsupported")
        for key in ("source_row_id", "projected_row_key", "click_target_key"):
            value = row.get(key)
            if populated(value) and (not isinstance(value, str) or not value.strip()):
                errors.append(f"{prefix}.{key} must be a non-empty synthetic fixture key")
        ordinal = row.get("row_ordinal")
        if populated(ordinal) and (
            not isinstance(ordinal, int) or isinstance(ordinal, bool) or ordinal < 0
        ):
            errors.append(f"{prefix}.row_ordinal must be a non-negative integer")
        timestamp = row.get("monotonic_time_ns")
        if populated(timestamp) and (
            not isinstance(timestamp, int) or isinstance(timestamp, bool) or timestamp < 0
        ):
            errors.append(f"{prefix}.monotonic_time_ns must be a non-negative integer")
        spans = row.get("highlight_spans_utf16")
        if populated(spans):
            if not isinstance(spans, list):
                errors.append(f"{prefix}.highlight_spans_utf16 must be an array")
            else:
                for span_index, span in enumerate(spans):
                    if (not isinstance(span, list) or len(span) != 2
                            or not all(isinstance(n, int) and not isinstance(n, bool) and n >= 0 for n in span)
                            or (len(span) == 2 and span[1] < span[0])):
                        errors.append(f"{prefix}.highlight_spans_utf16[{span_index}] must be [start,end] with 0 <= start <= end")
        refs = row.get("evidence_refs")
        if populated(refs) and (not isinstance(refs, list) or not refs):
            errors.append(f"{prefix}.evidence_refs must be a non-empty array")

    # Reject obvious accidental private-content fields at any nesting level.
    forbidden = {"message_text", "real_user_id", "server_identifier", "private_query"}
    def scan(value: Any, at: str = "$root") -> None:
        if isinstance(value, dict):
            for key, child in value.items():
                if str(key).lower() in forbidden:
                    errors.append(f"forbidden private-content field at {at}.{key}")
                scan(child, f"{at}.{key}")
        elif isinstance(value, list):
            for i, child in enumerate(value):
                scan(child, f"{at}[{i}]")
    scan(data)
    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipt", type=Path, help="populated F09 receipt in JSON form")
    args = parser.parse_args()
    errors = validate(args.receipt)
    if errors:
        print("F09 receipt schema: INVALID")
        for error in errors:
            print(f"- {error}")
        return 1
    print("F09 receipt schema: structurally valid (evidence not verified)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
