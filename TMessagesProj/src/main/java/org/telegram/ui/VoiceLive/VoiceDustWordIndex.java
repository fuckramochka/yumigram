package org.telegram.ui.VoiceLive;

/** One morph's pure row-local word lookup. The caller captures actual layout
 * positions/bounds once. Stable source identity and numeric first-tie rule
 * match the former linear lookup for every sampled pixel. */
final class VoiceDustWordIndex {
    private final float[] position, top, bottom, threshold;
    private final int[] sorted, row;
    private final float margin;
    private int count, rowCount, rowBits;
    private boolean haveRow;

    VoiceDustWordIndex(int capacity, float margin) {
        position = new float[capacity];
        top = new float[capacity];
        bottom = new float[capacity];
        threshold = new float[capacity];
        sorted = new int[capacity];
        row = new int[capacity];
        this.margin = margin;
    }

    void add(int sourceIndex, float x, float yTop, float yBottom) {
        final float limit = x - margin;
        if (Float.isNaN(x) || Float.isNaN(limit)) return;
        position[sourceIndex] = x;
        top[sourceIndex] = yTop;
        bottom[sourceIndex] = yBottom;
        threshold[sourceIndex] = limit;
        int at = count;
        // Numerically equal positions, including -0/+0, retain source order.
        while (at > 0 && x > position[sorted[at - 1]]) {
            sorted[at] = sorted[at - 1];
            at--;
        }
        sorted[at] = sourceIndex;
        count++;
        haveRow = false;
    }

    int find(float x, float y) {
        final int bits = Float.floatToRawIntBits(y);
        if (!haveRow || bits != rowBits) {
            rowCount = 0;
            for (int i = 0; i < count; i++) {
                final int word = sorted[i];
                // Preserve the former comparison, including NaN bounds.
                if (!(y < top[word] || y > bottom[word])) {
                    row[rowCount++] = word;
                }
            }
            rowBits = bits;
            haveRow = true;
        }
        // Descending thresholds, first true preserves the largest x and
        // first source identity when multiple words share that position.
        int lo = 0, hi = rowCount;
        while (lo < hi) {
            final int mid = (lo + hi) >>> 1;
            if (x >= threshold[row[mid]]) hi = mid;
            else lo = mid + 1;
        }
        return lo < rowCount ? row[lo] : -1;
    }
}
