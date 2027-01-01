package org.telegram.ui.VoiceLive;

import java.util.Arrays;

/** Stable sort of owner-local particle triples by their third float, using
 * Float.compare semantics (canonical NaN key, signed zero) and source index
 * tie-break. The raw payload of all three floats is preserved. */
public final class VoiceDustTripletSort {
    private VoiceDustTripletSort() {}

    public static void sort(float[] triples, int count, boolean enableRust) {
        if (count < 2) return;
        if (enableRust && count >= 512 && count <= 4096) {
            try {
                if (nativeSort(triples, count)) return;
            } catch (UnsatisfiedLinkError unavailable) {
                // Older app/native capability.
            }
        }
        sortJava(triples, count);
    }

    static void sortJava(float[] triples, int count) {
        if (count < 2) return;
        final long[] order = new long[count];
        for (int i = 0; i < count; i++) {
            final int bits = Float.floatToIntBits(triples[i*3+2]);
            final int sortable = bits ^ ((bits >> 31) & 0x7fffffff);
            order[i] = ((long) sortable << 32) | (i & 0xffffffffL);
        }
        Arrays.sort(order);
        final float[] copy = Arrays.copyOf(triples, count*3);
        for (int i = 0; i < count; i++) {
            final int j = (int) order[i];
            triples[i*3] = copy[j*3];
            triples[i*3+1] = copy[j*3+1];
            triples[i*3+2] = copy[j*3+2];
        }
    }

    static native boolean nativeSort(float[] triples, int count);
}
