package org.telegram.messenger.yumigram.update;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/** File and version checks shared by the offline test and the updater. */
final class YumiUpdateApkChecks {
    private static final long MAX_APK_BYTES = 1024L * 1024L * 1024L;

    private YumiUpdateApkChecks() {}

    static boolean permitsVersion(long downloaded, long installed, boolean verifiedActions) {
        return downloaded > installed || (verifiedActions && downloaded == installed);
    }

    /**
     * Move a digest-checked staging file into a private, content-addressed
     * location. Another download of the same commit cannot rewrite an APK
     * while the system installer is opening it.
     */
    static File publishActionsApk(File staging, File directory, String commit, String sha256, long bytes)
            throws IOException {
        if (directory == null || commit == null || !commit.matches("[a-fA-F0-9]{40,64}")
                || sha256 == null || !sha256.matches("[a-fA-F0-9]{64}")
                || bytes <= 0 || bytes > MAX_APK_BYTES || staging == null || !staging.isFile()
                || staging.length() != bytes || staging.getParentFile() == null
                || !staging.getParentFile().getCanonicalFile().equals(directory.getCanonicalFile())) {
            throw new IOException("Invalid Actions APK publication");
        }
        File destination = new File(directory, "Yumigram-" + commit.toLowerCase(Locale.ROOT)
                + "-" + sha256.toLowerCase(Locale.ROOT) + ".apk");
        if (!matchesSha256(destination, bytes, sha256)) {
            // On Android this is the same-directory OS rename, including API 24/25.
            // Never copy over a path the installer may have opened.
            if (!staging.renameTo(destination)) throw new IOException("Could not publish Actions APK");
        } else {
            staging.delete();
        }
        return destination;
    }

    static boolean matchesSha256(File file, long expectedBytes, String sha256) throws IOException {
        if (file == null || expectedBytes <= 0 || expectedBytes > MAX_APK_BYTES
                || sha256 == null || !sha256.matches("[a-fA-F0-9]{64}")
                || !file.isFile() || file.length() != expectedBytes) return false;
        byte[] expected = new byte[32];
        for (int i = 0; i < expected.length; i++) {
            expected[i] = (byte) ((Character.digit(sha256.charAt(i * 2), 16) << 4)
                    | Character.digit(sha256.charAt(i * 2 + 1), 16));
        }
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 unavailable", e);
        }
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[65536];
            long remaining = expectedBytes;
            while (remaining > 0) {
                int count = input.read(buffer, 0, (int) Math.min(remaining, buffer.length));
                if (count <= 0) return false;
                digest.update(buffer, 0, count);
                remaining -= count;
            }
            return input.read() == -1 && MessageDigest.isEqual(expected, digest.digest());
        }
    }
}
