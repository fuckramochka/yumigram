#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
"${RUSTC:-rustc}" --edition=2024 -O "$root/Tools/rust-migration/lrc_wire_oracle.rs" -o "$scratch/lrc-wire-oracle"
"${JAVAC:-javac}" --release 17 -d "$scratch" \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/music/LrcParser.java" \
    "$root/Tools/player-tests/LrcParserPropertyTest.java" \
    "$root/Tools/player-tests/LrcRustDifferentialTest.java"
"${JAVA:-java}" -Xmx1g -cp "$scratch" org.telegram.ui.music.LrcParserPropertyTest
"${JAVA:-java}" -Xmx1g -cp "$scratch" org.telegram.ui.music.LrcRustDifferentialTest "$scratch/lrc-wire-oracle" "$@"
