#!/usr/bin/env python3
"""Static validator for populated J02 install-over JSON receipts.

This checks receipt completeness and internal identity consistency only. It
does not inspect APKs, verify signatures, or prove that a device run happened.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any


PLACEHOLDERS = {"", "NOT_SET", "NOT_RECORDED", "NOT_VERIFIED", "NOT_RUN"}
HEX64 = re.compile(r"^[0-9a-fA-F]{64}$")
VALID_STATUS = {"PASS", "FAIL", "BLOCKED", "NOT_RUN"}


class DuplicateKeyError(ValueError):
    pass


def unique_object(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for key, value in pairs:
        if key in result:
            raise DuplicateKeyError("duplicate JSON object key")
        result[key] = value
    return result


def reject_constant(value: str) -> None:
    raise ValueError(f"non-standard JSON numeric constant: {value}")


def value_at(obj: dict[str, Any], dotted: str) -> Any:
    value: Any = obj
    for part in dotted.split("."):
        if not isinstance(value, dict) or part not in value:
            return None
        value = value[part]
    return value


def present(value: Any) -> bool:
    return value is not None and not (isinstance(value, str) and value in PLACEHOLDERS)


def validate(receipt: Any) -> list[str]:
    errors: list[str] = []
    if not isinstance(receipt, dict):
        return ["top-level JSON value must be an object"]

    schema = receipt.get("schema")
    status = receipt.get("status")
    if not isinstance(schema, str) or schema not in {"yumigram.j02.install.v1", "yumigram.j02.canary-state.v1"}:
        errors.append("schema must be yumigram.j02.install.v1 or yumigram.j02.canary-state.v1")
    if not isinstance(status, str) or status not in VALID_STATUS:
        errors.append("status must be PASS, FAIL, BLOCKED, or NOT_RUN")

    for key in ("pair_id", "run_id"):
        if not present(receipt.get(key)):
            errors.append(f"{key} is missing or a placeholder")

    if schema == "yumigram.j02.install.v1":
        paths = (
            "artifacts.baseline.filename_bytes_sha256_recomputed",
            "artifacts.candidate.filename_bytes_sha256_recomputed",
        )
        for path in paths:
            digest = value_at(receipt, path)
            if not isinstance(digest, str) or not HEX64.fullmatch(digest):
                errors.append(f"{path} must be a recomputed 64-character SHA-256")

        for path in (
            "artifacts.baseline.package_version_code_name_flavor_abi",
            "artifacts.candidate.package_version_code_name_flavor_abi",
            "artifacts.baseline.signer_certificate_sha256_schemes",
            "artifacts.candidate.signer_certificate_sha256_schemes",
            "device.model_api_build_fingerprint_abi",
            "fixture_revision",
        ):
            if not present(value_at(receipt, path)):
                errors.append(f"{path} is missing or a placeholder")

        for check in (
            "application_id_matches",
            "signer_certificate_matches",
            "version_code_install_compatible",
            "device_abi_supported",
        ):
            if value_at(receipt, f"pair_checks.{check}") != "PASS":
                errors.append(f"pair_checks.{check} must be PASS")

        installed_role = value_at(receipt, "install_step.installed_role")
        installed_hash = value_at(receipt, "install_step.installed_apk_sha256")
        valid_role = isinstance(installed_role, str) and installed_role in {"baseline", "candidate"}
        expected_hash = value_at(receipt, f"artifacts.{installed_role}.filename_bytes_sha256_recomputed") if valid_role else None
        if not valid_role:
            errors.append("install_step.installed_role must be baseline or candidate")
        if installed_hash != expected_hash:
            errors.append("installed_apk_sha256 must equal the recomputed digest for installed_role")

        command = value_at(receipt, "install_step.exact_command_and_exit")
        if status == "PASS":
            if not isinstance(command, str) or "adb install -r" not in command:
                errors.append("PASS install receipt must record an exact adb install -r command")
            if isinstance(command, str) and re.search(r"\b(uninstall|clear|pm\s+clear)\b", command, re.I):
                errors.append("install-over command must not uninstall or clear app data")
            if not present(value_at(receipt, "canaries.before_receipt_ref_digest")) or not present(value_at(receipt, "canaries.after_receipt_ref_digest")):
                errors.append("PASS requires before and after canary receipt references")
            if value_at(receipt, "canaries.comparison") != "PASS":
                errors.append("PASS requires canary comparison PASS")
            if value_at(receipt, "launch_route_result") != "PASS":
                errors.append("PASS requires launch_route_result PASS")

    elif schema == "yumigram.j02.canary-state.v1":
        for path in (
            "artifact_pair.baseline_apk_sha256_recomputed",
            "artifact_pair.candidate_apk_sha256_recomputed",
        ):
            digest = value_at(receipt, path)
            if not isinstance(digest, str) or not HEX64.fullmatch(digest):
                errors.append(f"{path} must be a recomputed 64-character SHA-256")
        installed_role = value_at(receipt, "artifact_pair.installed_role")
        installed_hash = value_at(receipt, "artifact_pair.installed_apk_sha256_observed")
        expected_path = {
            "baseline": "artifact_pair.baseline_apk_sha256_recomputed",
            "candidate": "artifact_pair.candidate_apk_sha256_recomputed",
        }.get(installed_role) if isinstance(installed_role, str) else None
        if expected_path is None:
            errors.append("artifact_pair.installed_role must be baseline or candidate")
        elif installed_hash != value_at(receipt, expected_path):
            errors.append("observed installed hash must match the installed role's recomputed hash")
        if status == "PASS":
            for path in (
                "canary_state.comparison.prefs",
                "canary_state.comparison.sqlite",
                "canary_state.comparison.files",
                "canary_state.comparison.package_launch_route",
            ):
                if value_at(receipt, path) != "PASS":
                    errors.append(f"PASS requires {path} = PASS")
            if value_at(receipt, "namespace.production_data_accessed") is not False:
                errors.append("PASS requires namespace.production_data_accessed = false")
            if value_at(receipt, "namespace.app_data_root_isolated") is not True:
                errors.append("PASS requires namespace.app_data_root_isolated = true")
            if value_at(receipt, "namespace.concurrent_run_collision_check") != "PASS":
                errors.append("PASS requires namespace.concurrent_run_collision_check = PASS")
            if value_at(receipt, "install_step.uninstall_or_data_clear_performed") is not False:
                errors.append("PASS install-over receipt requires uninstall_or_data_clear_performed = false")
            if installed_role == "candidate":
                command = value_at(receipt, "install_step.command")
                if not isinstance(command, str) or "adb install -r" not in command:
                    errors.append("PASS candidate install-over receipt must record adb install -r")
                if isinstance(command, str) and re.search(r"\b(uninstall|clear|pm\s+clear)\b", command, re.I):
                    errors.append("candidate install-over command must not uninstall or clear app data")
                if value_at(receipt, "install_step.exit_status") != 0:
                    errors.append("PASS candidate install-over receipt requires install_step.exit_status = 0")

    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipt", type=Path, help="JSON receipt using one of the documented J02 schemas")
    args = parser.parse_args()
    try:
        receipt = json.loads(
            args.receipt.read_text(encoding="utf-8"),
            object_pairs_hook=unique_object,
            parse_constant=reject_constant,
        )
    except (OSError, UnicodeDecodeError, json.JSONDecodeError, DuplicateKeyError, ValueError) as exc:
        print(f"invalid receipt: {exc}", file=sys.stderr)
        return 2
    errors = validate(receipt)
    if errors:
        print("J02 receipt: INVALID")
        for error in errors:
            print(f"- {error}")
        return 1
    print("J02 receipt: structurally consistent (not proof of APK/device truth)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
