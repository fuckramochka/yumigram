    // The source entities are stable-sorted by start. Independently compare
    // merged interval coverage with the returned segments in linear time.
    // This is structural validation, not a second full flag/URL sweep.
    static boolean coversSource(int[] rows, int[] wire) {
        int row = 0, out = 2;
        while (row < rows.length) {
            int start = rows[row], end = rows[row + 1];
            row += 4;
            while (row < rows.length && rows[row] <= end) {
                end = Math.max(end, rows[row + 1]);
                row += 4;
            }
            int cursor = start;
            while (cursor < end) {
                if (out >= wire.length || wire[out] != cursor ||
                        wire[out + 1] <= cursor || wire[out + 1] > end) return false;
                cursor = wire[out + 1];
                out += 4;
            }
        }
        return out == wire.length;
    }
