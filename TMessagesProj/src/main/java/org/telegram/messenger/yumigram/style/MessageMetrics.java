package org.telegram.messenger.yumigram.style;

/** Geometry for message context headers such as replies, forwards and comments. */
public final class MessageMetrics {
    public final int contextRowSize;
    public final int contextRowGap;
    public final int contextIconGap;
    public final int contextAvatarGap;
    public final int contextTextGap;
    public final float contextAvatarCornerFraction;

    public MessageMetrics(int contextRowSize, int contextRowGap, int contextIconGap,
                          int contextAvatarGap, int contextTextGap, float contextAvatarCornerFraction) {
        this.contextRowSize = contextRowSize;
        this.contextRowGap = contextRowGap;
        this.contextIconGap = contextIconGap;
        this.contextAvatarGap = contextAvatarGap;
        this.contextTextGap = contextTextGap;
        this.contextAvatarCornerFraction = contextAvatarCornerFraction;
    }

    public static MessageMetrics telegram() {
        return new MessageMetrics(16, 8, 6, 5, 4, 1f);
    }

    public static MessageMetrics yumi() {
        return new MessageMetrics(18, 8, 8, 6, 5, .72f);
    }

    public static MessageMetrics md3() {
        return new MessageMetrics(16, 6, 6, 5, 4, .5f);
    }

    public static MessageMetrics glass() {
        return new MessageMetrics(18, 10, 8, 7, 6, 1f);
    }
}
