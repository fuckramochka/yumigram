package org.telegram.messenger.yumigram.style;

/** Layout measurements owned by the profile surface, in dp except the text size in sp. */
public final class ProfileMetrics {

    public final int headerOffset;
    public final int expandedHeaderSpace;
    public final int collapsedHeaderSpace;
    public final int mediaHeaderHeight;
    public final int titleSize;
    public final int actionRowHeight;

    public ProfileMetrics(int headerOffset, int expandedHeaderSpace, int collapsedHeaderSpace,
                          int mediaHeaderHeight, int titleSize, int actionRowHeight) {
        this.headerOffset = headerOffset;
        this.expandedHeaderSpace = expandedHeaderSpace;
        this.collapsedHeaderSpace = collapsedHeaderSpace;
        this.mediaHeaderHeight = mediaHeaderHeight;
        this.titleSize = titleSize;
        this.actionRowHeight = actionRowHeight;
    }

    public ProfileMetrics withHeaderStyle(UiVariantProfile.ProfileHeaderStyle style) {
        switch (style) {
            case COMPACT:
                return new ProfileMetrics(148, 142, 116, 340, 23, actionRowHeight);
            case IDENTITY:
                return new ProfileMetrics(184, 168, 132, 380, 25, actionRowHeight);
            case COVER:
                return new ProfileMetrics(220, 190, 142, 460, 27, actionRowHeight);
            case STYLE_DEFAULT:
            default:
                return this;
        }
    }

    public static ProfileMetrics telegram() {
        return new ProfileMetrics(188, 152, 122, 400, 25, 74);
    }

    public static ProfileMetrics md3() {
        return new ProfileMetrics(176, 168, 132, 380, 24, 76);
    }

    public static ProfileMetrics glass() {
        return new ProfileMetrics(204, 180, 138, 440, 27, 80);
    }

    public static ProfileMetrics yumi() {
        return new ProfileMetrics(188, 160, 126, 400, 25, 74);
    }
}
