#!/usr/bin/env bash
# Diagnostic: compare exact baseline and current Java worker on the same JVM.
# No Android device, native memory, frame timing, or real user data involved.
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
music=TMessagesProj/src/main/java/org/telegram/ui/music
mkdir -p "$work/base-source" "$work/r1" "$work/r2"
for file in MusicLibraryFilter.java MusicLibraryProjection.java; do
    git -C "$root" show "$base:$music/$file" > "$work/base-source/$file"
done
probe="$root/Tools/player-tests/MusicProjectionRetentionProbe.java"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/r1" \
    "$work/base-source/MusicLibraryFilter.java" "$work/base-source/MusicLibraryProjection.java" "$probe"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/r2" \
    "$root/$music/MusicLibraryFilter.java" "$root/$music/MusicLibraryProjection.java" "$probe"
for mode in r1 r2 r2 r1 r1 r2; do
    printf '%s: ' "$mode"
    java -Xms128m -Xmx512m -cp "$work/$mode" org.telegram.ui.music.MusicProjectionRetentionProbe
done
