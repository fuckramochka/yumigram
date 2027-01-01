#!/usr/bin/env bash
# Exact host differential and optional native display comparator. Synthetic
# numeric inputs only; no playback, media, messages or accounts accessed.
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
cp "$here/Bench.java" "$here/bridge.c" "$here/matcher.rs" "$here/DurationNative.java" "$work/"
cd "$work"
python3 "$here/extract.py" "$root"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C panic=abort matcher.rs -o libduration.a
cc -shared -fPIC -O3 -Wall -Wextra -Werror -I"$jni" -I"$jni/linux" bridge.c libduration.a -ldl -lpthread -lm -o libduration.so
"$javac" DurationOracle.java DurationFast.java DurationNative.java Bench.java
"$java" -Xms128m -Xmx1g -cp . Bench "$@"
