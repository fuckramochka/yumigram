#!/usr/bin/env python3
"""Publish a signed Yumigram badge registry, retaining concurrent edits."""
import argparse
import base64
import json
import os
import re
import subprocess
import tempfile
import time
from pathlib import Path

REPO = "fuckramochka/yumigram"
BRANCH = "badge-registry"
FILE = f"repos/{REPO}/contents/badges.json"
PREFIX = b"yumigram-badges-v1|"


def run(cmd, **kwargs):
    return subprocess.run(cmd, capture_output=True, **kwargs)


def publish(args, key):
    public = key.with_suffix(".pub")
    public.write_bytes(subprocess.check_output(["openssl", "pkey", "-in", str(key), "-pubout"]))
    for _ in range(5):
        result = run(["gh", "api", f"{FILE}?ref={BRANCH}"])
        if result.returncode and b"HTTP 404" not in result.stderr:
            raise RuntimeError(result.stderr.decode())
        current = json.loads(result.stdout) if result.returncode == 0 else None
        data = {"version": 1, "revision": 0, "assignments": {}}
        if current:
            envelope = json.loads(base64.b64decode(current["content"]))
            encoded = envelope["payload"].encode("ascii")
            signature = key.with_suffix(".sig")
            signature.write_bytes(base64.b64decode(envelope["signature"], validate=True))
            verification = run(
                ["openssl", "dgst", "-sha256", "-verify", str(public), "-signature", str(signature)],
                input=PREFIX + encoded,
            )
            if verification.returncode:
                raise RuntimeError("Registry signature verification failed")
            data = json.loads(base64.b64decode(encoded, validate=True))
        assignments = data["assignments"]
        if args.action == "grant":
            if assignments.get(args.user_id) == args.badge:
                return
            assignments[args.user_id] = args.badge
        elif args.action == "revoke":
            if args.user_id not in assignments:
                return
            del assignments[args.user_id]
        elif current:
            return
        if current:
            data["revision"] += 1
        encoded = base64.b64encode(json.dumps(data, sort_keys=True, separators=(",", ":")).encode())
        signature = subprocess.check_output(
            ["openssl", "dgst", "-sha256", "-sign", str(key)], input=PREFIX + encoded
        )
        payload = json.dumps({"payload": encoded.decode(), "signature": base64.b64encode(signature).decode()}).encode()
        if len(payload) > 256 * 1024:
            raise RuntimeError("Registry exceeds the app's limit")
        body = {"branch": BRANCH, "message": f"{args.action} Yumigram badge",
                "content": base64.b64encode(payload).decode()}
        if current:
            body["sha"] = current["sha"]
        result = run(["gh", "api", "-X", "PUT", FILE, "--input", "-"], input=json.dumps(body).encode())
        if result.returncode == 0:
            print(f"Published badge registry revision {data['revision']}")
            return
        if not any(status in result.stderr for status in (b"HTTP 409", b"HTTP 422")):
            raise RuntimeError(result.stderr.decode())
        time.sleep(1)
    raise RuntimeError("Badge registry changed concurrently. Retry the operation.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("action", choices=("init", "grant", "revoke"))
    parser.add_argument("--user-id")
    parser.add_argument("--badge", type=int, choices=(1, 2, 3))
    parser.add_argument("--key", type=Path)
    args = parser.parse_args()
    if args.action != "init" and (not args.user_id or not re.fullmatch(r"[1-9][0-9]{0,18}", args.user_id)
                                  or int(args.user_id) > 2**63 - 1):
        parser.error("Supply a positive numeric Telegram user ID")
    if args.action == "grant" and not args.badge:
        parser.error("Supply badge 1, 2, or 3")
    with tempfile.TemporaryDirectory() as directory:
        key = Path(directory) / "signing.pem"
        key.touch(mode=0o600)
        key.write_bytes(args.key.read_bytes() if args.key else os.environ["YUMIGRAM_BADGE_SIGNING_KEY"].encode())
        publish(args, key)


if __name__ == "__main__":
    main()
