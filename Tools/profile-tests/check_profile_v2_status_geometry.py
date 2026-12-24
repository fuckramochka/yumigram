#!/usr/bin/env python3
"""Real source/pure geometry contract for level gap, grouped status centering, cap and fade."""
from pathlib import Path
import subprocess,tempfile
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
p=(ui/"ProfileActivity.java").read_text()
star=(ui/"Components/StarRatingView.java").read_text()
assert "final int x = (getMeasuredWidth() - dp(24)) / 2;" in star
assert "canvas.scale(visibility, visibility, 0, dp(12));" in star
assert "getProfileV2RatingLead()" in p and "badgeLead(dp(24), dp(4), ratingView.getVisibilityFactor())" in p
assert "ratingView.setTranslationY(isProfileV2User()" in p
assert "getProfileV2RatingTranslationY(translationY) : translationY - dp(5)" in p
assert "return ProfileV2StatusGeometry.ratingXOffset(ratingParams.leftMargin, width, statusParams.leftMargin," in p
assert "return ProfileV2StatusGeometry.ratingYTranslation(onlineTranslationY, statusParams.topMargin," in p
assert "return onlineX + (getProfileV2RatingLead() + Math.max(0f, customPhotoOffset * expanded)) * .5f;" in p
assert "return isProfileV2User() ? onlineY : onlineY + getRatingViewTranslationYOffset()" in p
assert "width = ProfileV2StatusGeometry.statusLayoutWidth(width, leading, onlineTextView.getScaleX()," in p
assert "final float lead = status ? Math.max(0, customPhotoOffset + getProfileV2RatingLead()) : 0;" in p
assert p.count("onlineX = getProfileV2StatusBaseX(")==2
assert "Math.round(getProfileV2RatingLead()) != profileV2RatingLeadPixels" in p
assert "ratingOwner != ratingView || onlineTextView == null || fragmentView == null" in p
assert "owner.postOnAnimation(() -> {" in p and "listView.isComputingLayout()" in p
assert "if (!isProfileV2User() || onlineTextView == null) return dp(22) * visibility;" in p
with tempfile.TemporaryDirectory() as out:
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,
                   str(ui/"ProfileV2StatusGeometry.java"),str(Path(__file__).with_name("ProfileV2StatusGeometryCheck.java"))],check=True)
    subprocess.run(["java","-cp",out,"org.telegram.ui.ProfileV2StatusGeometryCheck"],check=True)
print("16 actual rating/status source integration checks passed.")
