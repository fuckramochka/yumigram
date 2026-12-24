package org.telegram.ui.Cells;

/** The personal channel title band (Telegram-iOS 4334a025,
 * ProfilePersonalChannelCardView.swift:130–151). */
final class ProfileV2ChannelHeaderGeometry {
    private ProfileV2ChannelHeaderGeometry() { }

    static int subscribersWidth(int width, int inset, int desired) {
        return Math.max(0, Math.min(Math.max(0, desired), Math.min(width / 2, width - 2 * inset)));
    }

    static int titleWidth(int width, int inset, int gap, int countWidth) {
        return Math.max(0, width - 2 * inset - countWidth - (countWidth > 0 ? gap : 0));
    }

    static int titleLeft(int width, int inset, int titleWidth, boolean rtl) {
        return rtl ? Math.max(0, width - inset - titleWidth) : Math.min(width, inset);
    }

    static int subscribersLeft(int width, int inset, int countWidth, boolean rtl) {
        return rtl ? Math.min(width, inset) : Math.max(0, width - inset - countWidth);
    }
}
