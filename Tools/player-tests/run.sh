#!/usr/bin/env bash
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
temp="$(mktemp -d)"
trap 'rm -rf -- "$temp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$temp" \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/music/"{TrackSeekGesture,PlayerPositionClock}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/EndOfTrackTimer.java" \
    "$root/Tools/player-tests/"{TrackSeekGestureTest,PlayerPositionClockTest,EndOfTrackTimerTest}.java
java -cp "$temp" org.telegram.ui.music.TrackSeekGestureTest
java -cp "$temp" org.telegram.ui.music.PlayerPositionClockTest
java -cp "$temp" org.telegram.messenger.yumigram.player.EndOfTrackTimerTest
