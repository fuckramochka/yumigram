#!/usr/bin/env bash
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
temp="$(mktemp -d)"
trap 'rm -rf -- "$temp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$temp" \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/"{PlaybackProgressTicker,PendingAudioSeek,MusicPrefetchPlan}.java \
    "$root/Tools/player-tests/PlaybackEnduranceTest.java"
java -Xmx64m -cp "$temp" org.telegram.messenger.PlaybackEnduranceTest
