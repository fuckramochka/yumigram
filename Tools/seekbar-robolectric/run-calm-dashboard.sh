#!/usr/bin/env bash
# Offline native component replay only; no APK or logged-in account.
set -euo pipefail
: "${YUMI_ROBO_DEPS:?Offline Robolectric dependency path}"
: "${YUMI_ROBO_FRAMEWORKS:?Verified Android framework dependency path}"
: "${YUMI_ANDROID_JAR:?Uninstrumented Android API 30 compile jar}"
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd "$here/../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
git -C "$root" show f9258af3d06afd948861f78e464b705fb3057da9:TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java > "$work/baseline.java"
mkdir -p "$work/classes" "$work/aar"
shopt -s nullglob
for aar in "$YUMI_ROBO_DEPS"/*.aar; do
    unzip -p "$aar" classes.jar > "$work/aar/$(basename "$aar" .aar).jar"
done
cp="$YUMI_ROBO_DEPS/*:$work/aar/*:$YUMI_ANDROID_JAR"
python3 "$here/extract_calm_dashboard.py" "$root" "$work/baseline.java" "$here/DashExact.java.in" > "$work/DashExact.java"
"${JAVAC:-javac}" --release 17 -cp "$cp" -d "$work/classes" "$work/DashExact.java"
"${JAVA:-java}" -Xmx600m -Drobolectric.offline=true -Drobolectric.dependency.dir="$YUMI_ROBO_FRAMEWORKS" \
    -cp "$work/classes:$cp" org.junit.runner.JUnitCore DashExact
