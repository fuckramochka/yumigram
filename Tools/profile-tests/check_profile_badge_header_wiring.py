#!/usr/bin/env python3
"""Pin actual badge wrap reservation and first-load planned title centering wiring."""
from pathlib import Path
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
p=(ui/"ProfileActivity.java").read_text()
s=(ui/"ActionBar/SimpleTextView.java").read_text()
assert "public int getYumigramBadgeReservedWidth() {\n        return yumigramBadgeWidth();" in s
assert "width = Math.max(0, width - yumigramBadgeWidth());" in s
assert "nameTextView.getSideDrawablesSize(), nameTextView.getYumigramBadgeReservedWidth()" in p
assert "if (profileV2NameLineWidth != lineWidth || !TextUtils.equals(profileV2NameLineText, name))" in p
assert "profileV2NameLineCount = Math.min(2, layout.getLineCount());" in p
assert "return profileV2NameLineCount > 1 ? dp(34) : 0;" in p
start=p.index("public void calculatePositionsOnFirstLoad()")
end=p.index("private void setForegroundImage",start)
first=p[start:end]
assert "needLayoutText(1f, 0, false);" in first
assert "if (nameParams.width != oldWidth) nameTextView.requestLayout();" in first
assert "ProfileV2HeaderGeometry.centeredNameTranslation(listView.getMeasuredWidth(), nameTextView.getExactWidth()," in first
assert "ProfileV2HeaderGeometry.centeredNameTranslation(viewportWidth, nameTextView.getExactWidth()," in p
assert p.count("ProfileV2HeaderGeometry.centeredNameTranslation(")==2
assert "updateProfileV2ExpandedTitleX(1f);" in p
print("12 actual badge/title source wiring checks passed.")
