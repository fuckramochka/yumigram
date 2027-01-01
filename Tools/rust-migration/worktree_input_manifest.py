#!/usr/bin/env python3
"""Print a read-only provenance manifest for changed worktree paths.

The manifest contains Git identity, path/status metadata, and SHA-256 digests.
It does not include file contents. Secret-like paths and build output trees are
excluded before any file is opened.
"""

from __future__ import annotations

import hashlib
import json
import os
import re
import subprocess
import sys
from pathlib import Path


EXCLUDED_COMPONENTS = {".git", "target", "build", "out", "node_modules"}
SECRET_NAME = re.compile(
    r"(?:^|[/._-])(?:\.env(?:\..*)?|secrets?|credentials?|tokens?|passwords?|"
    r"private[-_]?keys?|id_rsa(?:\.pub)?|id_ed25519(?:\.pub)?)(?:$|[/._-])",
    re.IGNORECASE,
)
SECRET_SUFFIXES = {".jks", ".keystore", ".p12", ".pfx", ".pem", ".key", ".der"}


def run_git(*args: str) -> bytes:
    result = subprocess.run(
        ["git", *args], check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    return result.stdout


def display_path(raw: bytes) -> str:
    return os.fsdecode(raw).replace(os.sep, "/")


def excluded(path: str) -> bool:
    parts = path.split("/")
    name = parts[-1]
    return (
        any(part in EXCLUDED_COMPONENTS for part in parts)
        or bool(SECRET_NAME.search(path))
        or Path(name).suffix.lower() in SECRET_SUFFIXES
    )


def sha256_path(path: Path) -> str | None:
    if path.is_symlink():
        return hashlib.sha256(os.fsencode(os.readlink(path))).hexdigest()
    if not path.is_file():
        return None
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def status_entries() -> list[dict[str, object]]:
    records = run_git("status", "--porcelain=v1", "-z", "--untracked-files=all").split(b"\0")
    entries: list[dict[str, object]] = []
    index = 0
    while index < len(records):
        record = records[index]
        index += 1
        if not record:
            continue
        status = os.fsdecode(record[:2])
        raw_path = record[3:]
        path_text = display_path(raw_path)
        if "R" in status or "C" in status:
            index += 1  # The following NUL record is the old path.
        if excluded(path_text):
            continue
        path = Path(path_text)
        entries.append(
            {
                "path": path_text,
                "status": status,
                "sha256": sha256_path(path) if path.exists() or path.is_symlink() else None,
                "state": "present" if path.exists() or path.is_symlink() else "deleted",
            }
        )
    return sorted(entries, key=lambda entry: str(entry["path"]))


def submodule_entries() -> list[dict[str, str]]:
    try:
        raw = run_git("submodule", "status", "--recursive")
    except subprocess.CalledProcessError:
        return []
    result = []
    for line in raw.decode("utf-8", "replace").splitlines():
        if not line:
            continue
        marker = line[0]
        rest = line[1:].strip().split(maxsplit=1)
        if len(rest) != 2:
            continue
        commit, path = rest
        path = path.split(" (")[0]
        if not excluded(path):
            result.append({"path": path, "commit": commit, "state_marker": marker})
    return result


def main() -> int:
    try:
        manifest = {
            "format": "yumigram-worktree-input-manifest-v1",
            "head": run_git("rev-parse", "HEAD").decode().strip(),
            "head_tree": run_git("rev-parse", "HEAD^{tree}").decode().strip(),
            "changed_paths": status_entries(),
            "recursive_submodules": submodule_entries(),
            "limitations": [
                "Hashes bind current file bytes only; they do not prove build consumption.",
                "Clean tracked paths are omitted; this is not a complete repository inventory.",
                "Secret-like paths and generated build trees are intentionally omitted.",
                "No APK, toolchain, environment, dependency-cache, or signer identity is captured.",
            ],
        }
    except (OSError, subprocess.CalledProcessError) as error:
        print(f"manifest generation failed: {error}", file=sys.stderr)
        return 2
    json.dump(manifest, sys.stdout, ensure_ascii=True, indent=2, sort_keys=True)
    sys.stdout.write("\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
