#!/usr/bin/env bash
# Replays actual Android View dispatch using the production mini-player progress bounds.
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Directory of Maven jars and AARs}"
: "${YUMI_ROBO_FRAMEWORKS:?Directory of verified offline Robolectric framework jars}"
: "${YUMI_ANDROID_JAR:?Android API 30+ android.jar}"
here=$(cd "$(dirname "$0")" && pwd)
source="$here/../../TMessagesProj/src/main/java/org/telegram/ui/YumiMiniPlayerView.java"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar; do
    unzip -p "$archive" classes.jar > "$work/aar/$(basename "$archive" .aar).jar"
done
python3 - "$source" "$here/YumiMiniPlayerTouchRobolectricTest.java.in" "$work/YumiMiniPlayerTouchRobolectricTest.java" <<'PY'
from pathlib import Path
import re
import sys

source, template, target = map(Path, sys.argv[1:])
[params] = re.findall(r"(?sm)^        FrameLayout.LayoutParams progressParams =.*?(?=^        progressView.setColors)",
                      source.read_text())
target.write_text(template.read_text().replace("/* PRODUCTION_PROGRESS_BOUNDS */",
    params.replace("LayoutParams.MATCH_PARENT", "FrameLayout.LayoutParams.MATCH_PARENT")))
PY
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROID_JAR"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work/classes" "$work/YumiMiniPlayerTouchRobolectricTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -cp "$work/classes:$cp" org.junit.runner.JUnitCore org.telegram.ui.YumiMiniPlayerTouchRobolectricTest
