#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT HUP INT TERM
MUSIC="$ROOT/TMessagesProj/src/main/java/org/telegram/ui/music"
java -m jdk.compiler/com.sun.tools.javac.Main -d "$OUT" "$MUSIC/ArtworkImport.java" \
  "$ROOT/Tools/artwork-tests/ArtworkImportCheck.java"
java -cp "$OUT" org.telegram.ui.music.ArtworkImportCheck
java "$ROOT/Tools/player-tests/PlayerJavacParse.java" "$MUSIC/ArtworkManager.java" "$MUSIC/ArtworkImport.java"
python3 "$ROOT/Tools/artwork-tests/check_tint_routing.py"
python3 "$ROOT/Tools/artwork-tests/check_worker_ownership.py"
