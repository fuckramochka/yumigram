#!/usr/bin/env bash
# Offline runner; dependencies must already be provisioned (see README.md).
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Directory of Maven jars and AARs}"
: "${YUMI_ROBO_FRAMEWORKS:?Directory of checksum-verified offline Robolectric framework jars}"
: "${YUMI_ANDROID_JAR:?Android API 36 android.jar}"
: "${YUMI_ANDROIDX_CORE_AAR:?AndroidX Core 1.16.0 official AAR}"
root=$(cd "$(dirname "$0")/../.." && pwd)
base="$root/TMessagesProj/src/main/java/org/telegram/ui/music"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir -p "$work/classes" "$work/aar"
shopt -s nullglob
for archive in "$YUMI_ROBO_DEPS"/*.aar "$YUMI_ANDROIDX_CORE_AAR"; do
    name=$(basename "$archive" .aar)
    unzip -p "$archive" classes.jar > "$work/aar/$name.jar"
done
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROID_JAR"
if [[ ${1:-} == --dialog ]]; then
    shift
    player="$base/YumiMusicPlayer.java"
    if [[ $# == 1 ]]; then
        git -C "$root" show "$1:TMessagesProj/src/main/java/org/telegram/ui/music/YumiMusicPlayer.java" > "$work/YumiMusicPlayer.java"
        player="$work/YumiMusicPlayer.java"
    elif [[ $# != 0 ]]; then
        echo 'Usage: run.sh --dialog [git-revision-of-YumiMusicPlayer]' >&2
        exit 2
    fi
    python3 "$root/Tools/seekbar-robolectric/extract_dialog.py" "$player" > "$work/ProductionDialogSlice.java"
    "${JAVAC:-javac}" -J-Xmx350m --release 17 -cp "$cp" -d "$work/classes" \
        "$work/ProductionDialogSlice.java" "$root/Tools/seekbar-robolectric/YumiPlayerDialogRobolectricTest.java"
    "${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
        -cp "$work/classes:$cp" org.junit.runner.JUnitCore org.telegram.ui.YumiPlayerDialogRobolectricTest
    exit
fi
cat > "$work/AndroidUtilities.java" <<'JAVA'
package org.telegram.messenger;
// Only dp(float) is used by YumiSeekBar; this matches production rounding.
public final class AndroidUtilities {
    public static float density = 1;
    public static int dp(float value) {
        if (value == 0) return 0;
        return (int) Math.ceil(density * value);
    }
}
JAVA
if [[ $# == 1 ]]; then
    git -C "$root" show "$1:TMessagesProj/src/main/java/org/telegram/ui/music/YumiSeekBar.java" > "$work/YumiSeekBar.java"
    seekbar="$work/YumiSeekBar.java"
elif [[ $# == 0 ]]; then
    seekbar="$base/YumiSeekBar.java"
else
    echo 'Usage: run.sh [git-revision-of-YumiSeekBar]' >&2
    exit 2
fi
"${JAVAC:-javac}" -J-Xmx350m --release 17 -cp "$cp" -d "$work/classes" \
    "$work/AndroidUtilities.java" "$base/SeekBarInput.java" "$seekbar" \
    "$root/TMessagesProj_AppTests/src/androidTest/java/org/telegram/ui/YumiSeekBarInputTest.java" \
    "$root/Tools/seekbar-robolectric/YumiSeekBarRobolectricTest.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -cp "$work/classes:$cp" org.junit.runner.JUnitCore org.telegram.ui.YumiSeekBarRobolectricTest
