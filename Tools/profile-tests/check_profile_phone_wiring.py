#!/usr/bin/env python3
"""Source integration guard for binding and action routing (not an Android test)."""
from pathlib import Path

root = Path(__file__).resolve().parents[2]
profile = (root / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
assert "private boolean isFragmentPhoneNumber" not in profile, "Anonymous state must not leak between rows."
assert "ProfilePhoneRowState.visibleNumber(user.phone, vcardPhone)" in profile
assert "boolean hasPhone = !TextUtils.isEmpty(getProfilePhoneNumber(user));" in profile
action = profile.split("private boolean processOnClickOrPress", 1)[1].split("} else if (position == channelInfoRow", 1)[0]
assert "position == phoneRow ? getProfilePhoneNumber(user)" in action
assert 'Uri.parse("tel:+" + phone)' in action
assert 'newPlainText("label", "+" + phone)' in action
assert "ProfilePhoneRowState.isAnonymousNumber(phone)" in action
assert "anonymousNumber && phone.equals(user.phone)" in action
assert "if (!anonymousNumber)" in action
assert "if (user == null || TextUtils.isEmpty(phone)" in action
binding = profile.split("case VIEW_TYPE_TEXT_DETAIL_MULTILINE_2:", 1)[1]
assert "String phoneNumber = getProfilePhoneNumber(user);" in binding
assert "ProfilePhoneRowState.isAnonymousNumber(phoneNumber)" in binding
assert "detailCell.setEnabled(position != phoneRow || myProfile" in binding
assert "holder.getAdapterPosition() == phoneRow && !myProfile" in profile
assert "textToCopy = getProfilePhoneNumber(user);" in profile
print("15 ProfileActivity phone-row wiring assertions passed.")
