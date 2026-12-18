package org.telegram.messenger.yumigram.storage;

import java.io.File;
import java.io.IOException;
import java.util.regex.Pattern;

/** Resolve a physical file in a declared app cache, never an export or attach path. */
public final class PrivateAttachmentCache {
    private static final Pattern ATTACHMENT_NAME = Pattern.compile("-?\\d{1,20}_-?\\d{1,20}(\\.[a-zA-Z0-9]{1,16})?");
    private PrivateAttachmentCache() {}

    public static File find(File currentCache, String attachName, File... allowedCaches) {
        if (currentCache == null || attachName == null || !ATTACHMENT_NAME.matcher(attachName).matches()) return null;
        try {
            File canonicalCache = currentCache.getCanonicalFile();
            boolean approved = false;
            for (File allowed : allowedCaches) {
                if (allowed != null && canonicalCache.equals(allowed.getCanonicalFile())) {
                    approved = true;
                    break;
                }
            }
            if (!approved) return null;
            File local = new File(canonicalCache, attachName);
            // A symlink, including one pointing to another filename in the same cache, is not an attachment.
            return local.equals(local.getCanonicalFile()) && local.isFile() && local.length() > 0 ? local : null;
        } catch (IOException | SecurityException ignored) {
            return null;
        }
    }
}
