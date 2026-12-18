#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
base="$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/media"
"${JAVAC:-javac}" --release 17 -d "$work" "$base/LocalSvgBytes.java" "$base/StaticSvgGate.java" \
  "$base/StaticSvgPath.java" "$base/StaticSvgPrimitives.java" "$root/Tools/svg-tests/LocalSvgBytesCheck.java"
"${JAVA:-java}" -cp "$work" org.telegram.messenger.yumigram.media.LocalSvgBytesCheck
python3 - "$base/LocalSvgDocumentPreview.java" <<'PY'
import sys
from pathlib import Path
source = Path(sys.argv[1]).read_text()
for expected in ("if (!eligible(message, attachment, document))", "|| !eligible(message, attachment, current)",
                 "message.isEphemeral() || message.isSecretMedia() || message.isImportedForward()",
                 "fragment.getParentLayout().getLastFragment() == fragment", "if (!accepted) {\n            IN_FLIGHT.set(false);",
                 "OsConstants.O_NOFOLLOW", "sameFile(stat,Os.fstat(fd))"):
    assert expected in source, expected
for forbidden in ("new android.content.Intent", "startActivity(", "new WebView", "openConnection("):
    assert forbidden not in source, forbidden
print("Local SVG adapter: seven ownership, lifecycle and exact-file wiring checks; no external dispatch")
PY
