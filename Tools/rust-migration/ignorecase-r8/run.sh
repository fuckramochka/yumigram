#!/usr/bin/env bash
# Host-only exact differential of single-UTF16-unit matching. Synthetic pairs
# only; no account, user name, sticker collection or actual message data read.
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
cp "$here/Bench.java" "$here/IndexFast.java" "$here/IndexNative.java" "$here/bridge.c" "$here/matcher.rs" "$work/"
cd "$work"
python3 "$here/extract.py" "$root"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C panic=abort matcher.rs -o libindex.a
cc -shared -fPIC -O3 -Wall -Wextra -Werror -I"$jni" -I"$jni/linux" bridge.c libindex.a -ldl -lpthread -lm -o libindex.so
"$javac" IndexOracle.java IndexFast.java IndexProduction.java IndexNative.java Bench.java
"$java" -Xms128m -Xmx1g -cp . Bench "$@"
