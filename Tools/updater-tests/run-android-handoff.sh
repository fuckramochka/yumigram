#!/usr/bin/env bash
# Real Android Intent construction and framework flags, simulated packages/installer.
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Directory of Maven jars and AARs}"
: "${YUMI_ROBO_FRAMEWORKS:?Directory of verified offline Robolectric framework jars}"
: "${YUMI_ANDROID_JAR:?Android API 30+ android.jar}"
here=$(cd "$(dirname "$0")" && pwd)
src="$here/../../TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar; do
    unzip -p "$archive" classes.jar > "$work/aar/$(basename "$archive" .aar).jar"
done
python3 - "$src/YumiUpdateManager.java" "$here/ActionsHandoffRobolectricTest.java.in" "$work/ActionsHandoffRobolectricTest.java" <<'PY'
from pathlib import Path
import sys

production, template, out = map(Path, sys.argv[1:])
code = production.read_text()
first = code.index("    public static boolean hasMatchingSigner")
middle = code.index("    static InstallResult installVerifiedActionsApk", first)
tail = code.index("    private static boolean canHandoff", middle)
fragment = code[first:middle] + code[tail:code.rindex("}")]
out.write_text(template.read_text().replace("/* PRODUCTION_INSTALLER */", fragment))
PY
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROID_JAR"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work/classes" "$src/YumiUpdateApkChecks.java" \
    "$work/ActionsHandoffRobolectricTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -cp "$work/classes:$cp" org.junit.runner.JUnitCore org.telegram.messenger.yumigram.update.ActionsHandoffRobolectricTest
