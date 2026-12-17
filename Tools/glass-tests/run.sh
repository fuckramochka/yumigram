#!/bin/sh
set -eu
cd "$(dirname "$0")/../.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT HUP INT TERM
javac --release 17 -d "$out" \
  TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/GlassSurfaceMaterial.java \
  Tools/glass-tests/GlassSurfaceMaterialTest.java
java -cp "$out" org.telegram.messenger.yumigram.style.GlassSurfaceMaterialTest
