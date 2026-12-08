#!/usr/bin/env python3
"""Build and install a Python SDK ZIP on the Yumigram plugin test client."""
import argparse
import hashlib
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from uuid import uuid4


ROOT = Path(__file__).resolve().parents[2]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", help="ADB device serial")
    parser.add_argument("--package", default="me.yumigram.app.plugintest")
    parser.add_argument("--python", default="python3.11", help="Python 3.11 executable")
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_.]*\.plugintest", args.package):
        parser.error("--package must be the plugin test client's application ID")

    adb = ["adb"]
    if args.serial:
        adb += ["-s", args.serial]

    def run_adb(*command, **kwargs):
        return subprocess.run([*adb, *command], check=True, **kwargs)

    try:
        run_adb("shell", "run-as", args.package, "mkdir", "-p", "files/test-python-sdk")
        with tempfile.TemporaryDirectory() as out:
            subprocess.run([
                args.python, str(ROOT / "plugins-pysdk/tools/build_sdk.py"),
                "--out", out, "--channel", "stable", "--abi", "arm64-v8a",
            ], check=True)
            archive = Path(out) / "plugins_pysdk/sdk-arm64-v8a.zip"
            run_adb("shell", "am", "force-stop", args.package)
            with archive.open("rb") as stream:
                archive_id = hashlib.file_digest(stream, "sha256").hexdigest()[:12]
                stream.seek(0)
                temp = f"files/test-python-sdk/{uuid4().hex}.tmp"
                try:
                    run_adb(
                        "shell", "-T", f"run-as {args.package} sh -c 'cat > {temp}'",
                        stdin=stream,
                    )
                    run_adb("shell", "run-as", args.package, "mv", temp, "files/test-python-sdk/pending.zip")
                finally:
                    run_adb("shell", "run-as", args.package, "rm", "-f", temp)
        run_adb(
            "shell", "am", "start", "-W", "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER", "-p", args.package,
        )
        print(f"Staged SDK {archive_id}. Check the active SDK in the plugin settings.")
    except (OSError, subprocess.CalledProcessError) as error:
        sys.exit(f"Could not deploy the test SDK: {error}")


if __name__ == "__main__":
    main()
