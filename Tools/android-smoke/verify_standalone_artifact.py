#!/usr/bin/env python3
"""Verify the exact path and SHA-256 pair uploaded by Build Yumigram."""
import argparse
from hashlib import sha256
from pathlib import Path
import re

APK = "Yumigram-arm64-v8a.apk"
CI_PREFIX = "TMessagesProj/build/outputs/apk/"


def verify(root):
    relative = Path("afat/standalone") / APK
    apk = root / relative
    sidecar = apk.with_suffix(".apk.sha256")
    expected = {apk, sidecar}
    if root.is_symlink() or not root.is_dir():
        raise ValueError("missing or invalid artifact root")
    entries = list(root.rglob("*"))
    if any(p.is_symlink() for p in entries):
        raise ValueError("artifact contains a symbolic link")
    if {p for p in entries if not p.is_dir()} != expected:
        raise ValueError("expected exactly one standalone APK and checksum sidecar")
    if not all(p.is_file() for p in expected):
        raise ValueError("artifact entries must be regular files")
    if not 1 <= apk.stat().st_size <= 512 * 1024 * 1024 or sidecar.stat().st_size > 256:
        raise ValueError("artifact exceeds permitted bounds")
    record = sidecar.read_text(encoding="ascii")
    match = re.fullmatch(r"([0-9a-f]{64})  " + re.escape(CI_PREFIX + relative.as_posix()) + r"\n", record)
    if not match:
        raise ValueError("invalid CI sidecar SHA/path")
    digest = sha256()
    with apk.open("rb") as source:
        for chunk in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(chunk)
    if digest.hexdigest() != match[1]:
        raise ValueError("standalone APK SHA-256 mismatch")
    return apk.resolve()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("artifact", type=Path)
    args = parser.parse_args()
    try:
        print(verify(args.artifact))
    except (OSError, ValueError) as error:
        parser.exit(1, f"Artifact verification failed: {error}\n")


if __name__ == "__main__":
    main()
