#!/usr/bin/env python3
"""Check live photo scroll/tail/title wiring and pure measured geometry."""
from pathlib import Path
import subprocess,tempfile
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
p=(ui/"ProfileActivity.java").read_text()
assert p.count("paddingTop = listView.getMeasuredWidth() + getPhotoActionsExtraHeight();")==2
assert "firstRow.getTop() - listView.getMeasuredWidth() - getPhotoActionsExtraHeight() + actionBarHeight" in p
assert "view.getTop() - listView.getMeasuredWidth() - getPhotoActionsExtraHeight() + actionBarHeight" in p
assert "avatarImage.createBlurEffect(getPhotoActionsExtraHeight());" in p
assert "avatarsBlurView.setSize(getPhotoActionsExtraHeight());" in p
assert "avatarsBlurView.notifyUpdateSize();" in p and "avatarsViewPager.getPaddingRight(), tail);" in p
assert "savedScrollOffset += tail - oldTail;" in p and "savedScrollOffset = first.getTop() + tail - oldTail;" in p
assert "return getActionsExtraHeight() + (isProfileV2User() ? getProfileV2PhotoGap() : 0);" in p
assert "return getHeaderOnlyExtraHeight() + getActionsExtraHeight();" in p
assert "nameTextView.getPaddingTop(), nameTextView.getTextHeight(), nameTextView.getMeasuredHeight()" in p
assert "onlineTextView.getPaddingTop(), onlineTextView.getTextHeight(), onlineTextView.getMeasuredHeight()" in p
assert "updateProfileV2ExpandedTitleY(newTop + extraHeight, value, 0f);" in p
assert p.count("refreshProfileV2SettledPhotoTitle();")==2
assert "final float photoPillTop = photoBottom + dp(ProfileV2PhotoVerticalGeometry.PHOTO_BUTTONS_BELOW_DP);" in p
assert "currentExpandAnimatorValue > 0f || openAnimationInProgress && playProfileAnimation == 2" in p
assert "ProfileV2PhotoVerticalGeometry.interpolate(restPillTop, photoPillTop, fraction)" in p
assert "musicView.updatePosition(pillTop + dp(5.5f), fadeHeight);" in p
with tempfile.TemporaryDirectory() as out:
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(ui/"ProfileV2PhotoVerticalGeometry.java"),str(Path(__file__).with_name("ProfileV2PhotoVerticalGeometryCheck.java"))],check=True)
    subprocess.run(["java","-cp",out,"org.telegram.ui.ProfileV2PhotoVerticalGeometryCheck"],check=True)
print("17 production photo-tail/title/action routing assertions passed.")
