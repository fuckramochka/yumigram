package org.telegram.messenger;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.TextStyleSpan;

/** QA-only pure segment composition after Java source validation/classification. */
final class TextStyleRustBridge {
    static final int MIN_ENTITIES = 128;
    static final int MAX_ENTITIES = 1000;
    static final int MAX_RUNS = 1000;
    private static final int MAGIC = 0x53545931; // STY1

    private TextStyleRustBridge() {}
    interface Projector { int[] project(int[] rows); }
    private static native int[] projectNative(int[] rows);

    static ArrayList<TextStyleSpan.TextStyleRun> tryProject(
            ArrayList<TextStyleSpan.TextStyleRun> runs, int textLength) {
        return tryProject(runs, textLength, TextStyleRustBridge::projectNative);
    }

    static ArrayList<TextStyleSpan.TextStyleRun> tryProject(
            ArrayList<TextStyleSpan.TextStyleRun> runs, int textLength, Projector backend) {
        if (!BuildConfig.YUMI_CORE_QA_EXPERIMENT || runs == null || backend == null ||
                runs.size() < MIN_ENTITIES || runs.size() > MAX_ENTITIES || textLength <= 0) {
            return null;
        }
        try {
            int[] rows = pack(runs, textLength);
            if (rows == null) return null;
            ArrayList<TextStyleSpan.TextStyleRun> candidate =
                    decode(runs, rows, textLength, backend.project(rows));
            // STY1 empty also represents a run-cap overflow. Never accept it
            // for non-empty source until the Java owner confirms that result.
            return candidate == null || candidate.isEmpty() ? null : candidate;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    // Java owns actual TLRPC objects. Native only receives the first row index
    // representing each reference identity; it never sees text/URL/account IDs.
    static int[] pack(ArrayList<TextStyleSpan.TextStyleRun> runs, int textLength) {
        if (runs == null || runs.size() > MAX_ENTITIES || textLength <= 0) return null;
        int[] rows = new int[4 * runs.size()];
        IdentityHashMap<TLRPC.MessageEntity, Integer> urls = null;
        int previousStart = -1;
        for (int i = 0; i < runs.size(); i++) {
            TextStyleSpan.TextStyleRun r = runs.get(i);
            if (r == null || r.start < 0 || r.start < previousStart ||
                    r.end <= r.start || r.end > textLength) return null;
            int url = -1;
            if (r.urlEntity != null) {
                if (urls == null) urls = new IdentityHashMap<>();
                Integer prior = urls.get(r.urlEntity);
                if (prior == null) {
                    urls.put(r.urlEntity, i);
                    url = i;
                } else {
                    url = prior;
                    // A mutable source that somehow changed during Java
                    // classification cannot be safely projected natively.
                    if (rows[4 * url] != r.start || rows[4 * url + 1] != r.end) return null;
                }
            }
            rows[4 * i] = r.start;
            rows[4 * i + 1] = r.end;
            rows[4 * i + 2] = r.flags;
            rows[4 * i + 3] = url;
            previousStart = r.start;
        }
        return rows;
    }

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

    static ArrayList<TextStyleSpan.TextStyleRun> decode(
            ArrayList<TextStyleSpan.TextStyleRun> source, int[] rows, int textLength, int[] wire) {
        if (source == null || rows == null || rows.length != 4 * source.size() ||
                source.size() > MAX_ENTITIES || textLength <= 0 || wire == null ||
                wire.length < 2 || wire[0] != MAGIC || wire[1] < 0 || wire[1] > MAX_RUNS ||
                wire.length != 2 + 4 * wire[1]) return null;
        if (wire[1] > 0 && !coversSource(rows, wire)) return null;
        int unionFlags = 0;
        for (int i = 0; i < source.size(); i++) unionFlags |= rows[i * 4 + 2];
        ArrayList<TextStyleSpan.TextStyleRun> result = new ArrayList<>(wire[1]);
        int previousEnd = -1;
        int previousFlags = 0;
        int previousOwner = -2;
        for (int p = 2; p < wire.length; p += 4) {
            int start = wire[p], end = wire[p + 1], flags = wire[p + 2], owner = wire[p + 3];
            if (start < 0 || start < previousEnd || end <= start || end > textLength ||
                    (flags & ~unionFlags) != 0 || owner < -1 || owner >= source.size() ||
                    (previousEnd == start && previousFlags == flags && previousOwner == owner)) return null;
            TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
            run.start = start;
            run.end = end;
            run.flags = flags;
            if (owner >= 0) {
                if (rows[owner * 4 + 3] != owner || rows[owner * 4] > start ||
                        rows[owner * 4 + 1] < end || source.get(owner).urlEntity == null) return null;
                run.urlEntity = source.get(owner).urlEntity;
            }
            result.add(run);
            previousEnd = end;
            previousFlags = flags;
            previousOwner = owner;
        }
        return result;
    }
}
