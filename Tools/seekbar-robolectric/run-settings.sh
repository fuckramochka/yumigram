#!/usr/bin/env bash
# Actual DialogRadioCell text measurement, with just theme/radio chrome stubbed.
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Directory of Maven jars and AARs}"
: "${YUMI_ROBO_FRAMEWORKS:?Directory of verified offline Robolectric framework jars}"
: "${YUMI_ANDROID_JAR:?Android API 30+ android.jar}"
: "${YUMI_ANDROIDX_CORE_AAR:?AndroidX Core official AAR}"
here=$(cd "$(dirname "$0")" && pwd)
app="$here/../../TMessagesProj/src/main"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar "$YUMI_ANDROIDX_CORE_AAR"; do
    unzip -p "$archive" classes.jar > "$work/aar/$(basename "$archive" .aar).jar"
done
python3 - "$app/res" "$work/labels.txt" <<'PY'
from pathlib import Path
from xml.etree import ElementTree as ET
import sys

resources, output = map(Path, sys.argv[1:])
labels = []
for locale, suffix in [('en', ''), ('ru', '-ru'), ('uk', '-uk')]:
    strings = ET.parse(resources / f'values{suffix}' / 'strings.xml')
    [label] = strings.findall("string[@name='YumiAvatarStyleDefault']")
    assert label.text and label.text.strip()
    value = label.text.strip().replace("\\'", "'")
    assert '\t' not in value and '\n' not in value
    labels.append(locale + '\t' + value)
output.write_text('\n'.join(labels) + '\n', encoding='utf-8')
PY
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROID_JAR"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work/classes" \
    "$app/java/org/telegram/ui/Cells/DialogRadioCell.java" \
    "$app/java/org/telegram/ui/Components/LayoutHelper.java" "$here"/settings-stubs/*.java \
    "$here/YumiAvatarChoiceRobolectricTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -Dyumi.settings.labels="$work/labels.txt" -cp "$work/classes:$cp" \
    org.junit.runner.JUnitCore org.telegram.ui.YumiAvatarChoiceRobolectricTest
