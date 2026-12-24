#!/usr/bin/env python3
"""Verify Profile V2 body uses the real section decoration without altering vertical spacing."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
profile = (ui / "ProfileActivity.java").read_text()
recycler = (ui / "Components/RecyclerListView.java").read_text()
decoration = (ui / "Components/BitmapSectionsItemDecoration.java").read_text()

# Real profile list path; profile header itself remains a full-width render.
assert "listView = new ClippedListView(context, resourcesProvider)" in profile
assert "listView.setLegacySections(false);" in profile
assert "listView.setSections(dp(16), dp(26), false);" in profile
assert "if (isProfileV2User()) {\n                        listView.setBitmapSectionsHorizontalPadding(ProfileV2ContentBand.horizontalInset(" in profile
assert "MeasureSpec.getSize(widthMeasureSpec), dp(16), dp(674)))" in profile
assert "measureProfileV2Cards = isProfileV2User()" in profile
assert "ProfileV2ContentBand.sectionWidth(getMeasuredWidth(), profileCardInset)" in profile
assert "narrowWideProfileCards" not in profile
assert "holder.itemView.measure(measureProfileV2Cards && RecyclerListView.isDefaultSectionView(holder.itemView)" in profile
assert "? profileCardWs : ws" in profile
# The bitmap decoration is the actual card row layout *and* draw path. Its
# stable rows use child edges, animated/forced/card backgrounds use horizontal padding.
assert "bitmapSectionsItemDecoration.setHorizontalPadding(padding);" in recycler
assert "RecyclerListView::isDefaultSectionView" in recycler
assert "this.horizontalPadding = padding;" in decoration
assert "outRect.left = outRect.right = horizontalPadding;" in decoration
assert "position == 0) outRect.top = enableTopPadding ? padding : AndroidUtilities.dp(4)" in decoration
assert "position == adapter.getItemCount() - 1) outRect.bottom = padding" in decoration
assert "parent.invalidateItemDecorations();" in decoration
assert "parent.getPaddingLeft() + padding" not in decoration
assert "- parent.getPaddingRight() - padding" not in decoration
assert decoration.count("parent.getPaddingLeft() + horizontalPadding") == 4
assert decoration.count("- parent.getPaddingRight() - horizontalPadding") == 4
assert "from.getLeft()," in decoration and "from.getRight()," in decoration
assert "final float left = child.getX();" in decoration
assert "final float right = left + child.getWidth();" in decoration

with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp,
                    str(ui / "ProfileV2ContentBand.java"), str(Path(__file__).with_name("ProfileV2ContentBandCheck.java"))], check=True)
    subprocess.run(["java", "-cp", tmp, "org.telegram.ui.ProfileV2ContentBandCheck"], check=True)
