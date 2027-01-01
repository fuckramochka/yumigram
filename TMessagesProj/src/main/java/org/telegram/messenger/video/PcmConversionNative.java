package org.telegram.messenger.video;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** Optional synchronous converter. The existing AudioBufferConverter owns the
 * selection and fallback; no decoder, timestamps or persistent PCM state moves. */
final class PcmConversionNative {
    private static final int MAX_SHORTS = 1 << 20;
    private static final int MAX_RATE = 384_000;
    private static final int UNKNOWN = 0, AVAILABLE = 1, UNAVAILABLE = 2;
    private volatile int capability = UNKNOWN;

    private static native boolean nativeAvailable();
    private static native int nativeConvert(ShortBuffer input, int position, int remaining, boolean swap,
            int inputRate, int inputChannels, ShortBuffer output, int outputCapacity, int outputRate, int outputChannels);

    private boolean available() {
        if (capability == UNKNOWN) {
            try {
                capability = nativeAvailable() ? AVAILABLE : UNAVAILABLE;
            } catch (UnsatisfiedLinkError unavailable) {
                capability = UNAVAILABLE;
            }
        }
        return capability == AVAILABLE;
    }

    ShortBuffer tryConvert(ShortBuffer input, int inputRate, int inputChannels, int outputRate, int outputChannels) {
        if (input == null || !input.isDirect() || input.remaining() == 0 || input.remaining() > MAX_SHORTS
                || (inputChannels != 1 && inputChannels != 2 && inputChannels != 6)
                || (outputChannels != 1 && outputChannels != 2) || input.remaining() % inputChannels != 0
                || inputRate <= 0 || inputRate > MAX_RATE || outputRate <= 0 || outputRate > MAX_RATE) return null;
        int count = input.remaining();
        int remixSize = count / inputChannels * outputChannels;
        if (remixSize > MAX_SHORTS) return null;
        double required = Math.ceil((double)remixSize * outputRate / inputRate);
        if (required > MAX_SHORTS - 10 || !available()) return null;
        int outputCapacity = (int) required + 10;
        ShortBuffer output = ByteBuffer.allocateDirect(outputCapacity * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        int written;
        try {
            written = nativeConvert(input, input.position(), count, input.order() != ByteOrder.nativeOrder(), inputRate,
                    inputChannels, output, outputCapacity, outputRate, outputChannels);
        } catch (UnsatisfiedLinkError unavailable) {
            capability = UNAVAILABLE;
            return null;
        }
        if (written < 0 || written > outputCapacity || written % outputChannels != 0) return null;
        // For a full-frame legacy remix the original input is fully consumed
        // even when resampling later drops frames or stops at its old boundary.
        // Publish only after native success, never mutate on fallback.
        input.position(input.limit());
        output.limit(written);
        return output;
    }
}
