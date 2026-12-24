#!/usr/bin/env python3
"""Source-bound regression for the existing alternate gift route (not an APK test)."""
from pathlib import Path
p = Path(__file__).resolve().parent.parent / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
s = p.read_text()
menu = s[s.index("private void createActionBarMenu(boolean animated)"):s.index("private void createAutoDeleteItem(Context context)")]
assert menu.count("giftAction = true;") == 2
assert "otherItem.addSubItem(gift_premium, R.drawable.msg_gift_premium, LocaleController.getString(R.string.ProfileSendAGift));\n                        giftAction = true;" in menu
assert "actionsView.set(ProfileActionsView.KEY_GIFT, giftAction\n                    && !(isProfileV2User() && actionsView.mode == ProfileActionsView.MODE_USER));" in menu
more = s[s.index("case ProfileActionsView.KEY_MORE:"):s.index("case ProfileActionsView.KEY_GIFT:")]
assert "final ActionBarMenuItem source = otherItem;" in more and "source.toggleSubMenu(null, actionsView);" in more and "source::isSubMenuShowing" in more
assert "} else if (id == gift_premium) {\n                    onGiftPermiumClicked();" in s
assert "case ProfileActionsView.KEY_GIFT:\n                        onGiftPermiumClicked();" in s
assert s.count("actionsView.set(ProfileActionsView.KEY_GIFT, gift);") == 2
print("7 source-bound gift alternate-route assertions passed")
