#!/usr/bin/env bash
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
music="$root/TMessagesProj/src/main/java/org/telegram/ui/music"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work" \
    "$music"/{QueueAccessibilityActions,QueueGestureSnapshot,PendingQueueRemoval}.java \
    "$root/Tools/player-tests/QueueAccessibilityActionsTest.java"
java -cp "$work" org.telegram.ui.music.QueueAccessibilityActionsTest
java "$root/Tools/player-tests/PlayerJavacParse.java" "$music/MusicQueueView.java"
