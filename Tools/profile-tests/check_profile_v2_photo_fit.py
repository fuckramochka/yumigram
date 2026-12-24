#!/usr/bin/env python3
"""Check the same fit policy at chat-header, direct photo and drag entry points."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
java = root / "TMessagesProj/src/main/java/org/telegram"
profile = (java / "ui/ProfileActivity.java").read_text()
chat = (java / "ui/Components/ChatAvatarContainer.java").read_text()
assert "if (!isProfileV2User()) return true;" in profile
assert "ProfileV2PhotoFit.fits(fragmentView.getMeasuredWidth(), fragmentView.getMeasuredHeight()," in profile
assert "listView.getMeasuredWidth(), dp(119) + dp(44) + dp(hasMusic || hasBalance ? 40 : 0))" in profile
assert "if (!fragmentOpened && expandPhoto && !canFitProfileV2ExpandedPhoto())" in profile
assert "if (canFitProfileV2ExpandedPhoto() && avatarsViewPager.hasImages()" in profile
assert "if (canFitProfileV2ExpandedPhoto() && (hasMainTabs ||" in profile
assert "!isPulledDown && !canFitProfileV2ExpandedPhoto()" in profile
assert "if (!expandAvatar() && isProfileV2User())" in profile
assert "if (byAvatar && YumiConfig.isProfileV2Enabled()" in chat
assert "args.getLong(\"topic_id\", 0L) == 0L" in chat
assert "ProfileV2PhotoFit.fits(viewport.getWidth(), viewport.getHeight()," in chat
assert "viewport.getWidth(), dp(119) + dp(44) + dp(hasPill ? 40 : 0)" in chat
assert chat.index("ProfileV2PhotoFit.fits(viewport") < chat.index("fragment.setPlayProfileAnimation(byAvatar ? 2 : 1)")
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,
        str(java/"messenger/yumigram/style/ProfileV2PhotoFit.java"),
        str(Path(__file__).with_name("ProfileV2PhotoFitCheck.java"))],check=True)
    subprocess.run(["java","-cp",tmp,"ProfileV2PhotoFitCheck"],check=True)
