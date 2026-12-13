package org.telegram.messenger.yumigram.style;

/** Geometry for message context rows and compact media cards. */
public final class MessageMetrics {
    public final int contextRowSize;
    public final int contextRowGap;
    public final int contextIconGap;
    public final int contextAvatarGap;
    public final int contextTextGap;
    public final float contextAvatarCornerFraction;
    public final int compactMediaRadius;
    /** Extra breathing room after a standalone message card; zero preserves Telegram's flow. */
    public final int standaloneCardGap;

    public MessageMetrics(int contextRowSize, int contextRowGap, int contextIconGap,
                          int contextAvatarGap, int contextTextGap, float contextAvatarCornerFraction,
                          int compactMediaRadius, int standaloneCardGap) {
        this.contextRowSize = contextRowSize;
        this.contextRowGap = contextRowGap;
        this.contextIconGap = contextIconGap;
        this.contextAvatarGap = contextAvatarGap;
        this.contextTextGap = contextTextGap;
        this.contextAvatarCornerFraction = contextAvatarCornerFraction;
        this.compactMediaRadius = compactMediaRadius;
        this.standaloneCardGap = standaloneCardGap;
    }

    public static MessageMetrics telegram() {
        return new MessageMetrics(16, 8, 6, 5, 4, 1f, 12, 0);
    }

    public static MessageMetrics yumi() {
        return new MessageMetrics(18, 8, 8, 6, 5, .72f, 16, 7);
    }

    public static MessageMetrics md3() {
        return new MessageMetrics(16, 6, 6, 5, 4, .5f, 12, 3);
    }

    public static MessageMetrics glass() {
        return new MessageMetrics(18, 10, 8, 7, 6, 1f, 20, 0);
    }
}
