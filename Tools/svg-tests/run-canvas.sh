#!/usr/bin/env bash
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Robolectric dependency directory}"
: "${YUMI_ROBO_FRAMEWORKS:?Offline Robolectric framework directory}"
: "${YUMI_ANDROID_JAR:?Android compile SDK JAR}"
root=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
base="$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/media"
cp="$YUMI_ROBO_DEPS/*:$YUMI_ANDROID_JAR"
mkdir -p "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar; do
  unzip -p "$archive" classes.jar > "$work/aar/$(basename "$archive" .aar).jar"
done
cp="$cp:$work/aar/*"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work" \
  "$base/StaticSvgGate.java" "$base/StaticSvgPath.java" "$base/StaticSvgPrimitives.java" "$base/StaticSvgCanvas.java" \
  "$root/Tools/svg-tests/StaticSvgNativeTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
  -cp "$work:$cp" org.junit.runner.JUnitCore org.telegram.messenger.yumigram.media.StaticSvgNativeTest
