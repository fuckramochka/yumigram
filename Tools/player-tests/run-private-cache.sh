#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
qa=$(mktemp -d)
trap 'rm -rf -- "$qa"' EXIT
javac --release 17 -d "$qa" \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/storage/PrivateAttachmentCache.java" \
    "$root/Tools/player-tests/PrivateAttachmentCacheTest.java"
java -cp "$qa" org.telegram.messenger.yumigram.storage.PrivateAttachmentCacheTest
