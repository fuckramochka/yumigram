#!/usr/bin/env bash
# Exact host differential and optional native/JNI comparator benchmark.
# No user/account/contact data or Android state is read.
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
cp "$here/Bench.java" "$here/bridge.c" "$here/TranslitNative.java" "$work/"
cd "$work"
python3 "$here/generate.py" "$root"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C panic=abort matcher.rs -o libtranslit.a
cc -shared -fPIC -O3 -Wall -Wextra -Werror -I"$jni" -I"$jni/linux" bridge.c libtranslit.a -ldl -lpthread -lm -o libtranslit.so
"$javac" TranslitOracle.java TranslitFast.java TranslitNative.java TranslitCached.java TranslitMutable.java Bench.java
"$java" -Xms128m -Xmx1g -cp . Bench "$@"
