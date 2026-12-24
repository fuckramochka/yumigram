package org.telegram.ui;

/** One source of truth for the displayed peer phone and its available actions. */
public final class ProfilePhoneRowState {
    private ProfilePhoneRowState() {}

    // A vCard-selected number takes precedence over the peer's public profile phone.
    public static String visibleNumber(String profilePhone, String vcardPhone) {
        if (vcardPhone != null && !vcardPhone.isEmpty()) {
            return vcardPhone;
        }
        return profilePhone != null && !profilePhone.isEmpty() ? profilePhone : null;
    }

    public static boolean isAnonymousNumber(String number) {
        if (number == null || number.length() != 11 || !number.startsWith("888")) {
            return false;
        }
        for (int i = 3; i < number.length(); i++) {
            char c = number.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }
}
