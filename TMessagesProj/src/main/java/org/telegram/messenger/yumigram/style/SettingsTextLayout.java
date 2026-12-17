package org.telegram.messenger.yumigram.style;

/** Positions already measured settings text without assuming a constant font height. */
public final class SettingsTextLayout {
    public final int height;
    public final int titleTop;
    public final int valueTop;

    private SettingsTextLayout(int height, int titleTop, int valueTop) {
        this.height = height;
        this.titleTop = titleTop;
        this.valueTop = valueTop;
    }

    public static SettingsTextLayout fit(int minimum, int title, int value, int gap, int inset, int divider) {
        final int spacing = value > 0 ? gap : 0;
        final int stack = title + spacing + value;
        final int contentHeight = Math.max(minimum, stack + inset * 2);
        final int titleTop = (contentHeight - stack) / 2;
        return new SettingsTextLayout(contentHeight + divider, titleTop, titleTop + title + spacing);
    }
}
