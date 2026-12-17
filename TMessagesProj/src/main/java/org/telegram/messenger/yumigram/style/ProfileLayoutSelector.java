package org.telegram.messenger.yumigram.style;

/** Keeps the user-profile feature switch independent of the surrounding style. */
public final class ProfileLayoutSelector {
    public enum Layout {
        LEGACY,
        USER_V2,
        VARIANT_CHAT
    }

    private ProfileLayoutSelector() {}

    public static boolean useUserV2Actions(Layout layout) {
        return layout == Layout.USER_V2;
    }

    /**
     * The channel gift view owns its existing eligibility rules. This is
     * only the parent profile's permission to render orbit presentation.
     */
    public static boolean allowGiftOrbits(long userId, boolean isBot, Layout layout) {
        return !isBot && (userId == 0 || layout == Layout.USER_V2);
    }

    public static Layout select(InterfaceStyle style, long userId, long chatId,
                                boolean isTopic, boolean userProfileV2Enabled) {
        if (isTopic) {
            return Layout.LEGACY;
        }
        if (userId != 0) {
            return userProfileV2Enabled ? Layout.USER_V2 : Layout.LEGACY;
        }
        if (chatId != 0 && style != InterfaceStyle.STANDARD_TELEGRAM) {
            return Layout.VARIANT_CHAT;
        }
        return Layout.LEGACY;
    }
}
