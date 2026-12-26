#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
qa=$(mktemp -d)
trap 'rm -rf -- "$qa"' EXIT
javac --release 17 -d "$qa" \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/StudioSwipeDirection.java" \
    "$root/Tools/standard-tests/StudioSwipeDirectionTest.java"
java -cp "$qa" org.telegram.ui.StudioSwipeDirectionTest

# Ensure the actual appearance routes consume the same explicit app direction
# and bounds. A helper-only RTL test missed this regression before.
python3 - "$root" <<'PYTEST'
from pathlib import Path
import sys
root = Path(sys.argv[1])
src = root / "TMessagesProj/src/main/java/org/telegram/ui"
activity = (src / "YumiInterfaceSettingsActivity.java").read_text()
strip = (src / "YumiorPreviewStrip.java").read_text()
manifest = (root / "TMessagesProj/src/main/AndroidManifest.xml").read_text()
assert 'android:supportsRtl="false"' in manifest
assert 'new YumiorPreviewStrip(context, LocaleController.isRTL, previewScrollFromStart)' in activity
assert 'previewScrollFromStart = previewCarousel.offsetFromStart()' in activity
assert 'new YumiorPreviewStrip(context, LocaleController.isRTL, 0)' in activity
assert 'boolean rtl = tabsScroll.isAppRtl();' in activity
assert 'boolean rtl = tabs.getLayoutDirection()' not in activity
assert 'previewCarousel.getLayoutDirection()' not in activity
assert 'new YumiorPreviewStrip.LogicalRow(context, tabsScroll.isAppRtl())' in activity
assert 'tabsScroll.centerChild(tabs[page], !UiStyleManager.isReducedMotionEnabled())' in activity
assert 'selectedPage[0] == page && tabsScroll.isAttachedToWindow()' in activity
assert 'setLayoutDirection(View.LAYOUT_DIRECTION_LTR)' in strip
assert 'super.onLayout(changed, left, top, right, bottom);' in strip
assert 'StudioSwipeDirection.logicalScroll(getScrollX(), lastExtent, rtl)' in strip
assert 'pendingFromStart >= 0 || extent != lastExtent' in strip
assert 'scrollTo(StudioSwipeDirection.physicalScroll(fromStart, extent, rtl), 0)' in strip
assert 'StudioSwipeDirection.childLeft(width, child.getLeft(), child.getRight(), true)' in strip
assert 'child.layout(mirroredLeft, child.getTop(), mirroredLeft + childWidth, child.getBottom())' in strip
print("PASS actual appearance carousel + Studio app-RTL integration (source contracts)")
PYTEST

python3 "$root/Tools/standard-tests/check_yumior_preview_card_measure.py" "$root"

python3 "$root/Tools/standard-tests/check_yumior_studio_viewport.py" "$root"

python3 "$root/Tools/standard-tests/check_yumior_studio_gesture.py" "$root"
