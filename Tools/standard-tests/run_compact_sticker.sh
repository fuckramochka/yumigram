#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
src="$root/TMessagesProj/src/main/java/org/telegram"
"${JAVAC:-javac}" --release 17 -d "$work" \
  "$src/messenger/yumigram/style/StickerDisplayBounds.java" \
  "$root/Tools/standard-tests/CompactStickerBoundsTest.java"
"${JAVA:-java}" -cp "$work" CompactStickerBoundsTest
python3 - "$src/ui/Cells/ChatMessageCell.java" <<'PY'
import sys
from pathlib import Path
source = Path(sys.argv[1]).read_text()
branch = source.split('} else if (messageObject.isAnyKindOfSticker()) {', 1)[1]
branch = branch.split('} else if (messageObject.isAnimatedEmoji()) {', 1)[0]
for guard in ('!messageObject.preview', '!messageObject.isAnimatedEmoji()', '!messageObject.isDice()',
              'UiStyleManager.getCurrent() != InterfaceStyle.STANDARD_TELEGRAM',
              'UiVariantProfile.Density.COMPACT',
              'maxWidth = StickerDisplayBounds.maxSide', 'maxHeight = StickerDisplayBounds.maxSide'):
    assert guard in branch, guard
print('Compact stickers: seven theme, media and dimension routing guards passed')
PY
