package org.telegram.messenger.yumigram.style;

/** Component-local measurements for the conversation list. Values are in dp. */
public final class ChatListMetrics {

    public final int rowHeight;
    public final int threeLineRowHeight;
    public final int forumRowHeight;
    public final int threeLineForumRowHeight;
    public final int avatarSize;
    public final float unreadCounterRadius;
    public final float forumCounterRadius;

    public ChatListMetrics(int rowHeight, int threeLineRowHeight, int forumRowHeight,
                           int threeLineForumRowHeight, int avatarSize, float unreadCounterRadius,
                           float forumCounterRadius) {
        this.rowHeight = rowHeight;
        this.threeLineRowHeight = threeLineRowHeight;
        this.forumRowHeight = forumRowHeight;
        this.threeLineForumRowHeight = threeLineForumRowHeight;
        this.avatarSize = avatarSize;
        this.unreadCounterRadius = unreadCounterRadius;
        this.forumCounterRadius = forumCounterRadius;
    }

    public static ChatListMetrics telegram() {
        return new ChatListMetrics(70, 76, 91, 86, 52, 11.5f, 10.33f);
    }

    public static ChatListMetrics md3() {
        // MD3's structured, content-forward rows need more vertical breathing room than the
        // compact Yumi spaces list and the original Telegram rows.
        return new ChatListMetrics(80, 90, 102, 96, 54, 8, 7);
    }

    public static ChatListMetrics glass() {
        return new ChatListMetrics(78, 86, 98, 94, 54, 14, 12);
    }

    public static ChatListMetrics yumi() {
        return new ChatListMetrics(74, 82, 94, 90, 50, 12, 10);
    }

    public ChatListMetrics withDensity(UiVariantProfile.Density density) {
        float scale = density == UiVariantProfile.Density.COMPACT ? 0.9f
                : density == UiVariantProfile.Density.SPACIOUS ? 1.1f : 1f;
        return new ChatListMetrics(
                Math.round(rowHeight * scale),
                Math.round(threeLineRowHeight * scale),
                Math.round(forumRowHeight * scale),
                Math.round(threeLineForumRowHeight * scale),
                Math.round(avatarSize * scale),
                unreadCounterRadius,
                forumCounterRadius
        );
    }

    /** Gives larger interface fonts enough vertical room without shrinking touch targets or avatars. */
    public ChatListMetrics withTextScale(float scale) {
        float rowScale = Math.max(1f, scale);
        return new ChatListMetrics(
                Math.round(rowHeight * rowScale),
                Math.round(threeLineRowHeight * rowScale),
                Math.round(forumRowHeight * rowScale),
                Math.round(threeLineForumRowHeight * rowScale),
                avatarSize,
                unreadCounterRadius,
                forumCounterRadius
        );
    }
}
