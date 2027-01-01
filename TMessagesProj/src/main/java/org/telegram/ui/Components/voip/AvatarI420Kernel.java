package org.telegram.ui.Components.voip;

import java.nio.ByteBuffer;

/** Owner-local avatar conversion. Video-frame allocation and lifetime stay in WebRTC. */
final class AvatarI420Kernel {
    private AvatarI420Kernel() {}

    static void convert(int[] argb, int w, int h, ByteBuffer y, ByteBuffer u, ByteBuffer v,
                        int sy, int su, int sv, boolean qa) {
        if (qa) {
            try {
                if (nativeConvert(argb, w, h, y, u, v, sy, su, sv)) return;
            } catch (UnsatisfiedLinkError ignored) {
                // Older native bundle; use the original integer color conversion.
            }
        }
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                final int c = argb[row * w + col];
                final int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                y.put(row * sy + col, (byte) (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16));
            }
        }
        for (int row = 0; row < h; row += 2) {
            for (int col = 0; col < w; col += 2) {
                final int c = argb[row * w + col];
                final int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                u.put((row >> 1) * su + (col >> 1), (byte) (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128));
                v.put((row >> 1) * sv + (col >> 1), (byte) (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128));
            }
        }
    }

    static native boolean nativeConvert(int[] argb, int w, int h, ByteBuffer y, ByteBuffer u,
                                        ByteBuffer v, int sy, int su, int sv);
}
