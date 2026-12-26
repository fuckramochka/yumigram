#!/usr/bin/env python3
"""Reject accidental reintroduction of retired decorative wave/drop primitives.

The old coordinate fixture targeted no production consumer after T9. Current
responsive geometry remains covered by dashboard layout, choice-group and
header tests; actual state drawables/palette are compiled separately.
"""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = root / "TMessagesProj/src"
pkg = source / "main/java/org/telegram/ui/Components/yumior"
assert not (pkg / "YumiorGeometry.java").exists()
style = (pkg / "YumiorStyle.java").read_text()
tokens = (pkg / "YumiorTokens.java").read_text()
assert not re.search(r'\b(?:seam|drop)\s*\(', style)
assert 'class ShapeDrawable' not in style
assert not re.search(r'\bseam\b', tokens)
# Check all source sets, resource XML and shipped scripts. Do not ban normal
# unrelated Telegram geometry such as share QR or profile animation.
obsolete = re.compile(r'\b(?:YumiorGeometry|HUB_SEAM_DP|DETAIL_SEAM_DP)\b|\bYumiorStyle\s*\.\s*(?:seam|drop)\b')
checked = 0
for path in source.rglob("*"):
    if not path.is_file() or path.suffix not in (".java", ".kt", ".xml", ".py", ".pro", ".kts", ".gradle"):
        continue
    checked += 1
    matches = obsolete.search(path.read_text(encoding="utf-8", errors="replace"))
    assert matches is None, (path.relative_to(root), matches.group() if matches else None)

# The retired seams are absent, not replaced by an arbitrary Canvas decoration.
hub = (source / "main/java/org/telegram/ui/YumiDashboard.java").read_text()
decor = (pkg / "YumiorPageDecoration.java").read_text()
assert not re.search(r'\.\s*seam\b', hub), 'stale removed palette token in dashboard'
assert 'YumiorDashboardLayout.inlineHeader(' in hub
assert 'YumiorDashboardLayout.releaseProgressWidth(' in hub
assert 'StyleSpec.of(style)' in hub and 'owner.openStylePreview(style)' in hub
assert 'paintTarget(button, () -> styleTileSurface(selected), () -> tokens.accent, YumiorStyle.CHOICE_RADIUS_DP)' in hub
assert 'class SeamView' not in decor
assert 'headerSurface' in tokens and 'heroAccent' in tokens
assert 'public static Drawable rounded(' in style
assert 'public static Drawable choiceBackground(' in style
assert 'public static Drawable outlinedControlBackground(' in style
print(f"PASS retired wave/drop removal and no references in {checked} source files; live component entry points retained.")
