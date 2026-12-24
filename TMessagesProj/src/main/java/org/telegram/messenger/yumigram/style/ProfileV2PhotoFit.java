package org.telegram.messenger.yumigram.style;

/** Whether an expanded Profile V2 photo leaves room for the action labels and the content. */
public final class ProfileV2PhotoFit {
    private ProfileV2PhotoFit() {}

    public static boolean fits(int viewportWidth, int viewportHeight, int photoWidth, int belowPhoto) {
        return viewportWidth > 0 && viewportHeight > 0 && photoWidth > 0 && belowPhoto >= 0
                && viewportWidth <= viewportHeight
                && (long) viewportHeight - photoWidth >= belowPhoto;
    }
}
