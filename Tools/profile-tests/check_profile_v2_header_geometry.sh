#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT HUP INT TERM
STYLE="$ROOT/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style"
java -m jdk.compiler/com.sun.tools.javac.Main -d "$OUT" "$STYLE/ProfileV2HeaderGeometry.java" \
  "$ROOT/Tools/profile-tests/ProfileV2HeaderGeometryCheck.java"
java -cp "$OUT" ProfileV2HeaderGeometryCheck
