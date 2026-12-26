package org.telegram.ui;

/** UI-only transfer state; a missing total is not a measured zero percent. */
final class YumiTransferPresentation {
    private YumiTransferPresentation() {}

    static int percent(long bytes, long total) {
        if (total <= 0) return -1;
        if (bytes <= 0) return 0;
        if (bytes >= total) return 100;
        // Avoid overflowing a long multiplication for unusually large metadata.
        return Math.min(99, (int) (100.0 * bytes / total));
    }

    static long safeBytes(long bytes) { return Math.max(0L, bytes); }
}
