#!/usr/bin/env bash
# Replay the production indicator method using a real AndroidX spring, offline.
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Directory of Maven jars and AARs}"
: "${YUMI_ROBO_FRAMEWORKS:?Directory of verified offline Robolectric framework jars}"
: "${YUMI_ANDROID_JAR:?Android API 30+ android.jar}"
: "${YUMI_ANDROIDX_CORE_AAR:?AndroidX Core official AAR}"
: "${YUMI_ANDROIDX_SPRING_AAR:?Pinned AndroidX dynamicanimation 1.0.0 AAR}"
: "${YUMI_ANDROIDX_COLLECTION_JAR:?AndroidX Collection 1.0.0 jar}"
test "$(sha256sum "$YUMI_ANDROIDX_SPRING_AAR" | awk '{print $1}')" = \
    ce005162c229bf308d2d5b12fb6cad0874069cbbeaccee63a8193bd08d40de04
here=$(cd "$(dirname "$0")" && pwd)
player="$here/../../TMessagesProj/src/main/java/org/telegram/ui/music"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar "$YUMI_ANDROIDX_CORE_AAR" "$YUMI_ANDROIDX_SPRING_AAR"; do
    unzip -p "$archive" classes.jar > "$work/aar/$(basename "$archive" .aar).jar"
done
python3 - "$player/YumiMusicPlayer.java" "$here/YumiDockMotionRobolectricTest.java.in" "$work/YumiDockMotionRobolectricTest.java" <<'PY'
from pathlib import Path
import re
import sys

production, template, target = map(Path, sys.argv[1:])
src = production.read_text()
[method] = re.findall(r"(?sm)^    private void updateDockPill\(boolean withAnim\).*?^    }", src)
fields = re.findall(r"(?m)^    private SpringAnimation dockPillSpring;", src)
assert len(fields) <= 1
target.write_text(template.read_text().replace("/* PRODUCTION */", method)
                  .replace("/* SPRING_FIELD */", "".join(fields)))
PY
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROIDX_COLLECTION_JAR:$YUMI_ANDROID_JAR"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work/classes" "$player/YumiMusicDockTab.java" \
    "$work/YumiDockMotionRobolectricTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -cp "$work/classes:$cp" org.junit.runner.JUnitCore org.telegram.ui.music.YumiDockMotionRobolectricTest
