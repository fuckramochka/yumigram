#!/usr/bin/env bash
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
music="$root/TMessagesProj/src/main/java/org/telegram/ui/music"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work" \
    "$music/MusicLibraryFilter.java" "$music/MusicLibraryProjection.java" \
    "$root/Tools/player-tests/MusicLibraryProjectionTest.java" \
    "$root/Tools/player-tests/MusicLibraryProjectionBackpressureTest.java"
java -cp "$work" org.telegram.ui.music.MusicLibraryProjectionTest
java -cp "$work" org.telegram.ui.music.MusicLibraryProjectionBackpressureTest "$@"
java "$root/Tools/player-tests/PlayerJavacParse.java" \
    "$music/MusicLibraryDialog.java" "$music/MusicLibraryController.java" "$music/MusicLibraryProjection.java"
