#!/usr/bin/env bash
# Offline delta parser, pure admission policy, static Android boundary and interoperability.
# --apply/--fixture support manual interop checks without running the entire test matrix.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
src="$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update"
sources=("$src/YumiDeltaPatch.java" "$src/YumiPatchInstallPolicy.java"
    "$here/DeltaPatchTest.java" "$here/PatchInstallPolicyTest.java")
if [ -n "${JAVAC:-}" ] || command -v javac >/dev/null 2>&1; then
    "${JAVAC:-javac}" --release 17 -d "$work" "${sources[@]}"
else
    # Some headless images ship the compiler module but not the javac launcher/ct.sym.
    "${JAVA:-java}" -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options \
        -d "$work" "${sources[@]}"
fi
parser=("${JAVA:-java}" -cp "$work" org.telegram.messenger.yumigram.update.DeltaPatchTest)
"${parser[@]}" "$@"
if [ "$#" -gt 0 ]; then
    exit 0
fi
"${JAVA:-java}" -cp "$work" org.telegram.messenger.yumigram.update.PatchInstallPolicyTest
python3 "$here/check_patch_import_route.py"

# Both directions exercise independent format implementations using synthetic
# fixtures, never a real user's APK or installed device.
mkdir "$work/java-fixture" "$work/python-fixture" "$work/staging"
"${parser[@]}" --fixture "$work/java-fixture"
PYTHONDONTWRITEBYTECODE=1 python3 "$root/Tools/yumpatch.py" verify \
    "$work/java-fixture/base.bin" "$work/java-fixture/java.yumpatch" \
    --target "$work/java-fixture/target.bin" >/dev/null

PYTHONDONTWRITEBYTECODE=1 python3 - "$work/python-fixture" <<'PY'
import random
import sys
import zipfile
from pathlib import Path

root = Path(sys.argv[1])
shared = random.Random(123).randbytes(120_000)
for filename, marker, moved in [("base.apk", b"old", False), ("target.apk", b"new", True)]:
    with zipfile.ZipFile(root / filename, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("AndroidManifest.xml", marker)
        if moved:
            archive.writestr("assets/new.txt", b"inserted")
        archive.writestr("assets/shared.bin", shared)
        archive.writestr("classes.dex", marker * 3200)
PY
PYTHONDONTWRITEBYTECODE=1 python3 "$root/Tools/yumpatch.py" create \
    "$work/python-fixture/base.apk" "$work/python-fixture/target.apk" \
    "$work/python-fixture/python.yumpatch" >/dev/null
output=$("${parser[@]}" --apply "$work/python-fixture/base.apk" \
    "$work/python-fixture/python.yumpatch" "$work/staging")
cmp -- "$output" "$work/python-fixture/target.apk"
echo 'PASS YUMPAT01 Java ↔ Python independent synthetic format interoperability (no APK installation)'
