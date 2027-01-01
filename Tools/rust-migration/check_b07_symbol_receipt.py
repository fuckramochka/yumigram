#!/usr/bin/env python3
"""Validate the shape and internal consistency of a supplied B07 JSON receipt.

This checks receipt fields only. It does not open APKs/ELFs, verify hashes,
inspect DWARF, prove provenance, or establish that a recorded build ID is true.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any

SHA256 = re.compile(r"^[0-9a-f]{64}$")
HEX_BUILD_ID = re.compile(r"^[0-9a-fA-F]+$")
TOP_FIELDS = {
    "status", "commit", "tree", "variant", "apk_sha256",
    "symbol_archive_sha256", "tools", "modules", "command", "exit_code",
}
TOOL_FIELDS = {"readelf", "addr2line", "ndk_version"}
MODULE_FIELDS = {
    "abi", "apk_path", "symbol_path", "apk_build_id", "symbol_build_id",
    "elf_class", "dwarf_sections_present",
}


def error(message: str) -> None:
    raise ValueError(message)


def require_text(obj: dict[str, Any], key: str, where: str) -> str:
    value = obj.get(key)
    if not isinstance(value, str) or not value.strip():
        error(f"{where}.{key} must be a non-empty string")
    return value.strip()


def require_recorded_text(obj: dict[str, Any], key: str, where: str) -> str:
    value = require_text(obj, key, where)
    if value.upper() in {"NOT_RUN", "NOT_RECORDED", "UNKNOWN", "UNAVAILABLE"}:
        error(f"{where}.{key} must identify a recorded value for CAPTURED status")
    return value


def validate(receipt: Any) -> list[str]:
    if not isinstance(receipt, dict):
        error("top-level JSON value must be an object")
    extra = set(receipt) - TOP_FIELDS
    missing = TOP_FIELDS - set(receipt)
    if missing or extra:
        error(f"top-level fields missing={sorted(missing)} extra={sorted(extra)}")

    status = require_text(receipt, "status", "receipt")
    if status not in {"NOT_RUN", "BLOCKED", "CAPTURED", "FAIL"}:
        error("status must be NOT_RUN, BLOCKED, CAPTURED, or FAIL")
    for key in ("commit", "tree", "variant", "command"):
        require_text(receipt, key, "receipt")
    for key in ("apk_sha256", "symbol_archive_sha256"):
        value = require_text(receipt, key, "receipt")
        if not SHA256.fullmatch(value):
            error(f"receipt.{key} must be a lowercase 64-character SHA-256")

    exit_code = receipt["exit_code"]
    if exit_code is not None and (not isinstance(exit_code, int) or isinstance(exit_code, bool)):
        error("receipt.exit_code must be an integer or null")

    tools = receipt["tools"]
    if not isinstance(tools, dict) or set(tools) != TOOL_FIELDS:
        error(f"receipt.tools must contain exactly {sorted(TOOL_FIELDS)}")
    for key in TOOL_FIELDS:
        require_text(tools, key, "receipt.tools")
    if status == "CAPTURED":
        for key in TOOL_FIELDS:
            require_recorded_text(tools, key, "receipt.tools")

    modules = receipt["modules"]
    if not isinstance(modules, list):
        error("receipt.modules must be an array")
    if status == "CAPTURED" and not modules:
        error("CAPTURED requires at least one module row")
    seen: set[tuple[str, str]] = set()
    for index, module in enumerate(modules):
        where = f"receipt.modules[{index}]"
        if not isinstance(module, dict) or set(module) != MODULE_FIELDS:
            error(f"{where} must contain exactly {sorted(MODULE_FIELDS)}")
        abi = require_text(module, "abi", where)
        apk_path = require_text(module, "apk_path", where)
        symbol_path = require_text(module, "symbol_path", where)
        key = (abi, apk_path)
        if key in seen:
            error(f"duplicate module row for ABI/path {key}")
        seen.add(key)
        apk_id = require_text(module, "apk_build_id", where)
        symbol_id = require_text(module, "symbol_build_id", where)
        if (not HEX_BUILD_ID.fullmatch(apk_id) or len(apk_id) % 2 != 0
                or not HEX_BUILD_ID.fullmatch(symbol_id) or len(symbol_id) % 2 != 0):
            error(f"{where} build IDs must contain an even number of hexadecimal characters")
        if status == "CAPTURED" and apk_id.lower() != symbol_id.lower():
            error(f"{where} APK and symbol build IDs differ")
        elf_class = require_text(module, "elf_class", where)
        if elf_class not in {"ELF32", "ELF64"}:
            error(f"{where}.elf_class must be ELF32 or ELF64")
        if not isinstance(module["dwarf_sections_present"], bool):
            error(f"{where}.dwarf_sections_present must be boolean")
        if status == "CAPTURED" and not module["dwarf_sections_present"]:
            error(f"{where} lacks recorded DWARF sections")
    if status == "CAPTURED" and exit_code != 0:
        error("CAPTURED requires exit_code 0")
    if status in {"NOT_RUN", "BLOCKED"} and modules:
        error(f"{status} receipt must not contain claimed module capture rows")
    return [f"validated {len(modules)} module row(s); receipt shape/consistency only"]


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipt", type=Path, help="JSON receipt to validate")
    args = parser.parse_args()
    try:
        receipt = json.loads(args.receipt.read_text(encoding="utf-8"))
        for line in validate(receipt):
            print(f"B07 RECEIPT OK: {line}")
    except (OSError, json.JSONDecodeError, ValueError) as exc:
        print(f"B07 RECEIPT INVALID: {exc}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
