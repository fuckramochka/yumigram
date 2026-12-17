#!/usr/bin/env python3
"""Static integration checks for the inline preview; not device layout tests."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main"
badge_package = root / "java/com/exteragram/messenger/badges"
span = (badge_package / "UserBadgeSpan.java").read_text()
animator = (badge_package / "YumiBadgeAnimator.java").read_text()
card = span.split("public static void showInfo(", 1)[1].split("public static void showGallery(", 1)[0]
append = span.split("public static CharSequence append(", 1)[1].split("private static CharSequence withInlineMark(", 1)[0]
assert "withInlineMark(name, span)" in append
assert "withInlineMark(exampleName" in card and "new UserBadgeSpan(null, 0, badge)" in card
assert "new YumiBadgeDrawable(this.badge)" in span and "if (!inlinePreview) startAnimationIfNeeded();" in span
assert "new YumiBadgeAnimator(host.getContext(), badge)" in card and "v -> preview.replay()" in card
assert "UiStyleManager.isReducedMotionEnabled()" in animator
assert "example.setContentDescription(exampleName)" in card
assert "View.TEXT_DIRECTION_RTL" in card and "setPaddingRelative(" in card
assert "YumigramBadgeReplayAction" in card and ".setView(content)" in card
assert all(unwanted not in card for unwanted in ("badgeFor(", "setUser(", "openProfile(", "example.setOnClickListener"))
keys = ("YumigramBadgeInlineLabel", "YumigramBadgeExampleName", "YumigramBadgeReplayAction")
for locale in ("values", "values-ru", "values-uk"):
    resource = ET.parse(root / "res" / locale / "yumigram_badges.xml")
    for key in keys:
        elements = resource.findall(f"./string[@name='{key}']")
        assert len(elements) == 1 and elements[0].text.strip(), (locale, key)
print("Badge preview: shared inline span, settled unassigned sample, original replay, accessibility labels and EN/RU/UK resources verified")
