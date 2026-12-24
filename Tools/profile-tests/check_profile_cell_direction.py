#!/usr/bin/env python3
"""Source-bound guards for retained V2 cells whose locale can change without recreation."""
from pathlib import Path
root = Path(__file__).resolve().parents[2]
cells = root / "TMessagesProj/src/main/java/org/telegram/ui/Cells"
action = (cells / "ProfileV2ActionCell.java").read_text()
detail = (cells / "TextDetailCell.java").read_text()
bio = (cells / "AboutLinkCell.java").read_text()
# SimpleTextView.setGravity does NOT itself invalidate a cached text layout.
simple = (cells.parent / "ActionBar/SimpleTextView.java").read_text()
assert "public void setGravity(int value) {\n        gravity = value;\n    }" in simple
assert "if (layoutRtl == LocaleController.isRTL) return;" in action
assert "textView.setGravity(layoutRtl ? Gravity.RIGHT : Gravity.LEFT);\n" in action
assert "textView.forceLayout();\n        requestLayout();" in action
assert "public void setText(CharSequence text, boolean divider) {\n        reconcileLayoutDirection();" in action
assert "public void setTextAndIcon(CharSequence text, int resId, boolean divider) {\n        reconcileLayoutDirection();" in action
assert "protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {\n        reconcileLayoutDirection();" in action
assert "if (profileV2DirectionInitialized && profileV2Rtl == rtl) return;" in detail
assert "textView.setGravity(leading);" in detail
assert "valueTextView.setGravity(leading);" in detail
assert "rightValueTextView.setGravity(trailing);" in detail
assert "getLayoutParams()).gravity = Gravity.TOP | leading;" in detail
assert "getLayoutParams()).gravity = Gravity.TOP | trailing;" in detail
assert "configureProfileV2ImageGeometry();\n        requestLayout();" in detail
assert "profileV2LabelColor == labelColor) {\n            reconcileProfileV2Direction();" in detail
assert "reconcileProfileV2Direction();\n        final int width" in detail
assert "imageParams.gravity = Gravity.TOP | (rtl ? Gravity.LEFT : Gravity.RIGHT);" in detail
assert "boolean changed = !profileV2DirectionInitialized || profileV2Rtl != rtl;" in bio
assert "valueTextView.setGravity(leading);" in bio
assert "Gravity.TOP | trailing;" in bio
assert "LocaleController.getString(R.string.DescriptionMore)" in bio
assert "if (!TextUtils.equals(showMoreTextView.getText(), more))" in bio
assert "final boolean presentationChanged = reconcileProfileV2Presentation();" in bio
assert "force || presentationChanged || maxWidth != lastMaxWidth" in bio
assert "textLayout = makeTextLayout(stringBuilder, maxWidth);" in bio
assert "LocaleController.isRTL ? StaticLayoutEx.ALIGN_RIGHT() : StaticLayoutEx.ALIGN_LEFT()" in bio
# Both existing palette paths re-evaluate direction even if the color didn't change.
assert bio.count("if (reconcileProfileV2Presentation())") >= 2
print("27 retained-holder V2 locale wiring constraints passed; Android instrumentation pending.")
