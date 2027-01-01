package org.telegram.ui.Components;

/** Exact eight luminance quantiles of the record-cancel dust's sampled pixels.
 * Uses a bounded histogram instead of sorting a duplicate for every sample.
 * Particle selection, randomness, colors and positions belong to the caller. */
final class VoiceDustQuantiles {
    record Result(int count, int[] edges) {}

    private VoiceDustQuantiles() {}

    static Result analyze(int[] px, int w, int h, int step) {
        final int[] histogram = new int[256];
        int count = 0;
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                final int c = px[y*w+x];
                if ((c >>> 24) > 24) {
                    final int luminance = (((c >>> 16) & 255)*3 + ((c >>> 8) & 255)*6 + (c & 255))/10;
                    histogram[luminance]++;
                    count++;
                }
            }
        }
        if (count == 0) return new Result(0, null);
        final int[] edges = new int[8];
        int cumulative = histogram[0], luminance = 0;
        for (int i = 0; i < 8; i++) {
            // Same zero-based rank as sorted[Math.min(count-1,(i+1)*count/8)].
            final int rank = Math.min(count - 1, (i + 1) * count / 8);
            if (rank < 0) throw new ArrayIndexOutOfBoundsException(rank);
            while (cumulative <= rank) {
                cumulative += histogram[++luminance];
            }
            edges[i] = luminance;
        }
        return new Result(count, edges);
    }
}
