package org.telegram.messenger.yumigram.media;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

public final class LocalSvgBytes {
    private LocalSvgBytes() {}

    public static boolean isSvg(String name, String mime) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(".svg")
                || mime != null && "image/svg+xml".equalsIgnoreCase(mime.trim());
    }

    public static boolean safeBasename(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,80}\\.[A-Za-z0-9]{1,12}");
    }

    public static byte[] read(InputStream input) throws java.io.IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        for (;;) {
            int n = input.read(buffer, 0, Math.min(buffer.length, StaticSvgGate.MAX_BYTES + 1 - output.size()));
            if (n < 0) return output.size() == 0 ? null : output.toByteArray();
            if (n == 0 || n > StaticSvgGate.MAX_BYTES - output.size()) return null;
            output.write(buffer, 0, n);
        }
    }
}
