#!/usr/bin/env python3
"""Static privacy/shape lint for explicitly supplied JSON receipt files.

This tool only opens paths passed on the command line. It does not discover
files, inspect environment variables, read logs or account data, or upload or
modify any artifact. A clean result is not evidence that source logs were
redacted correctly and does not constitute I02/J09 acceptance.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any


REQUIRED = {
    "apk_sha256",
    "package_id",
    "version",
    "variant",
    "signer_fingerprint",
    "abi",
    "case_id",
    "run_id",
    "start_utc",
    "end_utc",
    "device_model",
    "android_api",
    "build_fingerprint",
    "network_class",
    "app_state",
    "observed_outcome",
    "redaction_result",
    "status",
}
ALLOWED_STATUS = {"not_run", "blocked", "failed", "passed"}
ALLOWED_REDACTION = {"passed", "failed", "not_applicable"}
FORBIDDEN_KEY_PARTS = {
    "password", "authkey", "sessionkey", "phone", "userid", "accountid",
    "username", "handle", "messagebody", "chatid", "privatekey",
    "walletsecret", "databasedump", "rawlog", "logszip", "requestpayload",
    "responsepayload",
}
SECRET_TEXT = re.compile(
    r"(?i)(?:bearer\s+[a-z0-9._~+/=-]{12,}|-----BEGIN [A-Z ]*PRIVATE KEY-----|"
    r"\b[0-9a-f]{64,}\b|\b[A-Za-z0-9+/]{48,}={0,2}\b)"
)
PHONE_LIKE = re.compile(r"(?<!\w)\+?\d[\d ()-]{7,}\d(?!\w)")
SHA256 = re.compile(r"^[0-9a-fA-F]{64}$")
UTC = re.compile(r"^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d+)?Z$")


def reject_duplicate_keys(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("duplicate JSON object key")
        result[key] = value
    return result


def reject_non_json_constant(value: str) -> None:
    raise ValueError(f"non-JSON numeric constant: {value}")


def key_path(path: str, key: str) -> str:
    return f"{path}.{key}" if path else key


def walk(value: Any, path: str = ""):
    if isinstance(value, dict):
        for key, child in value.items():
            yield key_path(path, str(key)), str(key), child
            yield from walk(child, key_path(path, str(key)))
    elif isinstance(value, list):
        for index, child in enumerate(value):
            yield from walk(child, f"{path}[{index}]")


def lint_document(doc: Any, file_label: str) -> tuple[list[str], str | None]:
    findings: list[str] = []
    if not isinstance(doc, dict):
        return [f"{file_label}: root must be a JSON object"], None

    missing = sorted(REQUIRED - {str(k) for k in doc})
    for name in missing:
        findings.append(f"{file_label}: missing required field {name}")

    digest = doc.get("apk_sha256")
    if digest is not None and (not isinstance(digest, str) or not SHA256.fullmatch(digest)):
        findings.append(f"{file_label}: apk_sha256 must be 64 hexadecimal characters")
        digest = None

    if "status" in doc and (
        not isinstance(doc["status"], str) or doc["status"] not in ALLOWED_STATUS
    ):
        findings.append(f"{file_label}: status must be one of not_run/blocked/failed/passed")
    if "redaction_result" in doc and (
        not isinstance(doc["redaction_result"], str)
        or doc["redaction_result"] not in ALLOWED_REDACTION
    ):
        findings.append(f"{file_label}: redaction_result is outside the declared vocabulary")
    lifecycle_fields = {
        "transition",
        "owner_before",
        "owner_after",
        "callback_disposition",
    }
    # Any lifecycle-specific field opts the receipt into the complete lifecycle
    # tuple. This catches a missing transition/callback field without treating a
    # generic fixture_alias on an ordinary receipt as a lifecycle declaration.
    if lifecycle_fields.intersection(doc):
        for name in ("fixture_alias", "owner_before", "owner_after", "callback_disposition"):
            if name not in doc:
                findings.append(f"{file_label}: lifecycle receipt missing {name}")
        if "transition" not in doc:
            findings.append(f"{file_label}: lifecycle receipt missing transition")
    for name in ("start_utc", "end_utc"):
        if name in doc and (not isinstance(doc[name], str) or not UTC.fullmatch(doc[name])):
            findings.append(f"{file_label}: {name} must be an ISO-8601 UTC timestamp ending in Z")

    for path, raw_key, child in walk(doc):
        normalized = re.sub(r"[^a-z0-9]", "", raw_key.lower())
        if normalized == "syntheticuserid":
            pass  # Explicitly permitted only as a test-only synthetic identifier.
        elif normalized == "tokenpresent":
            if not isinstance(child, bool):
                findings.append(f"{file_label}: {path} must be a boolean presence flag")
        elif any(part in normalized for part in FORBIDDEN_KEY_PARTS) or "token" in normalized:
            findings.append(f"{file_label}: forbidden field name at {path}")
        if isinstance(child, str):
            # These two digest fields are required artifact identities, not
            # secret material. The broad 64-hex detector otherwise rejects
            # every populated receipt before the bundle can be linted.
            digest_identity = (
                normalized in {"apksha256", "signerfingerprint"}
                and SHA256.fullmatch(child) is not None
            )
            if not digest_identity and SECRET_TEXT.search(child):
                findings.append(f"{file_label}: secret-like scalar at {path}")
            elif not digest_identity and PHONE_LIKE.search(child):
                findings.append(f"{file_label}: phone-like scalar at {path}")
    return findings, digest.lower() if isinstance(digest, str) and SHA256.fullmatch(digest) else None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipts", nargs="+", type=Path, help="explicit JSON receipt paths")
    args = parser.parse_args(argv)
    all_findings: list[str] = []
    digests: dict[str, str] = {}
    for path in args.receipts:
        try:
            raw = path.read_bytes()
        except OSError as exc:
            all_findings.append(f"{path}: cannot read explicitly supplied file ({exc.__class__.__name__})")
            continue
        # A size cap prevents accidentally feeding a raw log bundle to this schema checker.
        if len(raw) > 1_000_000:
            all_findings.append(f"{path}: JSON receipt exceeds 1 MiB static-lint limit")
            continue
        try:
            doc = json.loads(
                raw,
                object_pairs_hook=reject_duplicate_keys,
                parse_constant=reject_non_json_constant,
            )
        except (UnicodeDecodeError, json.JSONDecodeError, ValueError):
            all_findings.append(f"{path}: invalid UTF-8 JSON receipt")
            continue
        findings, digest = lint_document(doc, path.name)
        all_findings.extend(findings)
        if digest:
            digests[path.name] = digest

    if len(set(digests.values())) > 1:
        all_findings.append("bundle: receipts use more than one apk_sha256")
    if all_findings:
        for finding in all_findings:
            print(f"FAIL {finding}")
        return 1
    print(f"PASS static receipt shape/privacy lint: {len(args.receipts)} file(s); not runtime or redaction proof")
    return 0


if __name__ == "__main__":
    sys.exit(main())
