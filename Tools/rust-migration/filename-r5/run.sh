#!/usr/bin/env bash
# Exhaustive host equivalence test of the actual filename sanitizer owner.
# No file paths are opened or written from test data; strings only.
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
[[ -f "$jni/jni.h" && -f "$jni/linux/jni_md.h" ]] || { echo 'Set JNI_INCLUDE to JDK include directory.' >&2; exit 1; }
cp "$here/Bench.java" "$here/bridge.c" "$here/matcher.rs" "$here/FilenameNative.java" "$work/"
cd "$work"
python3 "$here/extract.py" "$root"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C panic=abort matcher.rs -o libfilename.a
cc -shared -fPIC -O3 -Wall -Wextra -Werror -I"$jni" -I"$jni/linux" bridge.c libfilename.a -ldl -lpthread -lm -o libfilename.so
"$javac" FilenameOracle.java FilenamePattern.java FilenameFast.java FilenameNative.java Bench.java
"$java" -Xms128m -Xmx1g -cp . Bench "$@"
