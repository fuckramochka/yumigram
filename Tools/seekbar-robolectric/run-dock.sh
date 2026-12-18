#!/usr/bin/env bash
# Offline API 30 checks for the actual player dock views; see README.md.
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Directory of Maven jars and AARs}"
: "${YUMI_ROBO_FRAMEWORKS:?Directory of verified offline Robolectric framework jars}"
: "${YUMI_ANDROID_JAR:?Android API 30+ android.jar}"
: "${YUMI_ANDROIDX_CORE_AAR:?AndroidX Core official AAR}"
here=$(cd "$(dirname "$0")" && pwd)
player="$here/../../TMessagesProj/src/main/java/org/telegram/ui/music"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar "$YUMI_ANDROIDX_CORE_AAR"; do
    unzip -p "$archive" classes.jar > "$work/aar/$(basename "$archive" .aar).jar"
done
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROID_JAR"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work/classes" \
    "$player/YumiMusicDockTab.java" "$player/YumiMusicDockLayout.java" \
    "$here/YumiMusicDockTabRobolectricTest.java" "$here/YumiMusicDockLayoutRobolectricTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -cp "$work/classes:$cp" org.junit.runner.JUnitCore \
    org.telegram.ui.music.YumiMusicDockTabRobolectricTest org.telegram.ui.music.YumiMusicDockLayoutRobolectricTest
