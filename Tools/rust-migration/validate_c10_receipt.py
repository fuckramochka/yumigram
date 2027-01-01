#!/usr/bin/env python3
"""Static completeness/identity validator for one C10 JSON receipt.

This tool does not calculate scores, infer parity, validate APKs, or establish
that measurements happened. It only rejects incomplete or internally
inconsistent receipt data. Usage: python3 validate_c10_receipt.py RECEIPT.json
"""
import json
import math
import re
import sys
from pathlib import Path


MISSING = {"", "MISSING", "NOT_SET", "NOT_RECORDED", "TODO", "UNKNOWN"}
EVIDENCE_CLASSES = {"kernel", "bridge-inclusive", "whole-app", "host-only"}
ORDERS = {"AB", "BA", "ABBA", "BAAB"}
SHA256 = re.compile(r"^[0-9a-fA-F]{64}$")


def unique_object(pairs):
    """Reject ambiguous JSON objects instead of silently taking the last key."""
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate JSON key: {key!r}")
        result[key] = value
    return result


def present(value):
    return value is not None and not (isinstance(value, str) and value.strip() in MISSING)


def validate(row):
    errors = []

    def need(path, value):
        if not present(value):
            errors.append(f"missing {path}")

    for key in ("scenario_id", "route", "slice_contract_revision", "run_id", "pair_id"):
        need(key, row.get(key))
    if row.get("evidence_class") not in EVIDENCE_CLASSES:
        errors.append("evidence_class must be kernel, bridge-inclusive, whole-app, or host-only")

    for role in ("baseline", "candidate"):
        obj = row.get(role)
        if not isinstance(obj, dict):
            errors.append(f"{role} must be an object")
            continue
        for key in ("commit", "tree", "apk_sha256"):
            need(f"{role}.{key}", obj.get(key))
        digest = obj.get("apk_sha256")
        if present(digest) and not SHA256.fullmatch(str(digest)):
            errors.append(f"{role}.apk_sha256 must be 64 hexadecimal characters")

    device = row.get("device")
    if not isinstance(device, dict):
        errors.append("device must be an object (host-only still needs an explicit host identity)")
    else:
        for key in ("model_ram", "android_api", "abi_flavor", "refresh_rate_hz"):
            need(f"device.{key}", device.get(key))
        if row.get("evidence_class") != "host-only" and device.get("physical") is not True:
            errors.append("non-host evidence must explicitly set device.physical=true")

    conditions = row.get("conditions")
    if not isinstance(conditions, dict):
        errors.append("conditions must be an object")
    else:
        for key in ("build_profile", "toolchain", "thermal", "power", "network", "cache", "fixture_id", "fixture_seed", "fixture_size", "fixture_sha256"):
            need(f"conditions.{key}", conditions.get(key))
        digest = conditions.get("fixture_sha256")
        if present(digest) and not SHA256.fullmatch(str(digest)):
            errors.append("conditions.fixture_sha256 must be 64 hexadecimal characters")

    sampling = row.get("sampling")
    if not isinstance(sampling, dict):
        errors.append("sampling must be an object")
    else:
        for key in ("warmup_count", "repetitions", "valid_count", "invalidated_count", "invalidated_reasons", "order"):
            need(f"sampling.{key}", sampling.get(key))
        for key in ("warmup_count", "repetitions", "valid_count", "invalidated_count"):
            value = sampling.get(key)
            if present(value) and (not isinstance(value, int) or isinstance(value, bool) or value < 0):
                errors.append(f"sampling.{key} must be a nonnegative integer")
        if all(isinstance(sampling.get(k), int) and not isinstance(sampling.get(k), bool) for k in ("repetitions", "valid_count", "invalidated_count")):
            if sampling["valid_count"] + sampling["invalidated_count"] != sampling["repetitions"]:
                errors.append("valid_count + invalidated_count must equal repetitions")
        if present(sampling.get("order")) and sampling["order"] not in ORDERS:
            errors.append("sampling.order must be AB, BA, ABBA, or BAAB")
        if sampling.get("invalidated_count", 0) and not sampling.get("invalidated_reasons"):
            errors.append("invalidated_reasons required when invalidated_count is nonzero")

    raw = row.get("raw_samples")
    if not isinstance(raw, dict):
        errors.append("raw_samples must be an object")
    else:
        need("raw_samples.path", raw.get("path"))
        need("raw_samples.sha256", raw.get("sha256"))
        if present(raw.get("sha256")) and not SHA256.fullmatch(str(raw["sha256"])):
            errors.append("raw_samples.sha256 must be 64 hexadecimal characters")

    denominators = row.get("metric_denominators")
    if not isinstance(denominators, dict) or not denominators:
        errors.append("metric_denominators must name each reported metric's denominator")
    else:
        denominator_reasons = row.get("metric_denominator_reasons", {})
        if not isinstance(denominator_reasons, dict):
            errors.append("metric_denominator_reasons must be an object when supplied")
            denominator_reasons = {}
        for metric, denominator in denominators.items():
            if not present(denominator):
                errors.append(f"metric_denominators.{metric} is missing")
            elif isinstance(denominator, bool):
                errors.append(f"metric_denominators.{metric} must be a positive number or non-empty text")
            elif isinstance(denominator, (int, float)):
                if not math.isfinite(denominator) or denominator <= 0:
                    errors.append(f"metric_denominators.{metric} must be finite and positive")
            elif isinstance(denominator, str):
                if not denominator.strip():
                    errors.append(f"metric_denominators.{metric} must be non-empty text")
                elif denominator.strip().upper() == "NOT APPLICABLE":
                    if not present(denominator_reasons.get(metric)):
                        errors.append(f"metric_denominator_reasons.{metric} required for NOT APPLICABLE")
            else:
                errors.append(f"metric_denominators.{metric} must be a positive number or non-empty text")

    for variant in ("baseline_metrics", "candidate_metrics"):
        metrics = row.get(variant)
        if not isinstance(metrics, dict):
            errors.append(f"{variant} must be an object")
            continue
        for key in ("median", "p95", "p99", "dispersion", "units"):
            need(f"{variant}.{key}", metrics.get(key))
        quantiles = []
        for key in ("median", "p95", "p99"):
            value = metrics.get(key)
            if present(value):
                if (not isinstance(value, (int, float)) or isinstance(value, bool)
                        or not math.isfinite(value) or value < 0):
                    errors.append(f"{variant}.{key} must be a finite nonnegative number")
                else:
                    quantiles.append(value)
        if len(quantiles) == 3 and (quantiles[1] < quantiles[0] or quantiles[2] < quantiles[1]):
            errors.append(f"{variant} quantiles must satisfy median <= p95 <= p99")
        units = metrics.get("units")
        if present(units) and (not isinstance(units, str) or not units.strip()):
            errors.append(f"{variant}.units must be a non-empty string")

    for key in ("parity_result", "parity_receipt", "conclusion_rule", "reviewer", "date"):
        need(key, row.get(key))
    return errors


def main(argv):
    if len(argv) != 2:
        print(__doc__.strip(), file=sys.stderr)
        return 2
    path = Path(argv[1])
    try:
        row = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique_object)
    except (OSError, json.JSONDecodeError, ValueError) as exc:
        print(f"cannot read JSON receipt: {exc}", file=sys.stderr)
        return 2
    if not isinstance(row, dict):
        print("receipt root must be an object", file=sys.stderr)
        return 2
    errors = validate(row)
    if errors:
        print("C10 receipt incomplete/inconsistent:")
        print("\n".join(f"- {error}" for error in errors))
        return 1
    print("C10 receipt shape and internal fields are complete; measurement truth and scoring remain unverified.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
