#!/usr/bin/env bash
# Standalone host differential + optional benchmark. Nothing here is linked
# into the Android application or used to inspect account/user data.
set -Eeuo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
rustc="${RUSTC:-rustc}"
java="${JAVA:-java}"
javac="${JAVAC:-javac}"
java_home="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v "$java")")")")}"
jni="${JNI_INCLUDE:-$java_home/include}"
[[ -f "$jni/jni.h" && -f "$jni/linux/jni_md.h" ]] || {
  echo "Set JNI_INCLUDE to your JDK include directory (Linux host)." >&2; exit 1;
}
for name in Prepared.java Bench.java matcher.rs bridge.c; do cp "$here/$name" "$work/"; done
cd "$work"
python3 "$here/extract.py" "$root"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C panic=abort matcher.rs -o libsettings.a
cc -shared -fPIC -O3 -Wall -Wextra -Werror -I"$jni" -I"$jni/linux" bridge.c libsettings.a -o libsettings.so -ldl -lpthread -lm
"$javac" Oracle.java Fixtures.java Prepared.java ExactCandidate.java Bench.java
"$java" -Xms128m -Xmx1g -cp . Bench "$@"
