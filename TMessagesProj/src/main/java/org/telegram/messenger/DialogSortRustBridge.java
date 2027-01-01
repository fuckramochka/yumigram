package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.BooleanSupplier;
import org.telegram.tlgen.TLGen_Dialog;
import org.telegram.tlgen.TLGen_Dialog_dialogFolder;

/**
 * QA-only primitive chat ordering. Java retains its current owner, mutable
 * dialog/draft objects, filters, list identity and stable sort semantics.
 */
final class DialogSortRustBridge {
    static final int MIN_ROWS = 1024;
    static final int MAX_ROWS = 20_000;
    private static final Comparator<TLGen_Dialog> EQUAL = (a, b) -> 0;

    private DialogSortRustBridge() {}

    interface KeySource {
        int filteredPin(TLGen_Dialog dialog);
        long date(TLGen_Dialog dialog);
    }
    interface Projector { int[] project(long[] keys, boolean filterOrder); }
    private static native int[] projectNative(long[] keys, boolean filterOrder);

    static boolean shouldConsider(ArrayList<TLGen_Dialog> dialogs) {
        return BuildConfig.YUMI_CORE_QA_EXPERIMENT && dialogs != null &&
                dialogs.getClass() == ArrayList.class &&
                dialogs.size() >= MIN_ROWS && dialogs.size() <= MAX_ROWS;
    }

    static boolean trySort(ArrayList<TLGen_Dialog> dialogs, boolean filterOrder,
                           KeySource source, BooleanSupplier current) {
        return trySort(dialogs, filterOrder, source, current, DialogSortRustBridge::projectNative);
    }

    static boolean trySort(ArrayList<TLGen_Dialog> dialogs, boolean filterOrder,
                           KeySource source, BooleanSupplier current, Projector backend) {
        if (!shouldConsider(dialogs) || source == null || current == null || backend == null) return false;
        TLGen_Dialog[] original;
        int[] order;
        try {
            if (!current.getAsBoolean() || !worthSnapshot(dialogs, filterOrder, source)) return false;
            original = dialogs.toArray(new TLGen_Dialog[0]);
            int n = original.length;
            if (n < MIN_ROWS || n > MAX_ROWS) return false;
            long[] keys = new long[2 * n];
            for (int i = 0; i < n; i++) {
                if (!fillKey(original[i], filterOrder, source, keys, 2*i)) return false;
            }
            order = backend.project(keys, filterOrder);
            if (!verify(keys, filterOrder, order) || dialogs.size() != n || !current.getAsBoolean()) return false;

            // No JNI-owned objects/state. Recheck input references AND all
            // policy keys before applying the permutation. Observable changes
            // invalidate the snapshot; caller performs original sort instead.
            long[] pair = new long[2];
            for (int i = 0; i < n; i++) {
                if (dialogs.get(i) != original[i] ||
                        !fillKey(original[i], filterOrder, source, pair, 0) ||
                        pair[0] != keys[2*i] || pair[1] != keys[2*i+1]) return false;
            }
            if (!current.getAsBoolean() || dialogs.size() != n) return false;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }

        // Scope is restricted to the exact ArrayList class on the caller's
        // main UI owner. No structural clear/add or replacement of the list.
        // Preserve ArrayList.sort's iterator invalidation/modCount behavior:
        // setting the verified permutation does not change modCount, then an
        // equal comparator stable sort preserves order and invalidates old
        // iterators exactly like the original Collections.sort.
        for (int i = 0; i < original.length; i++) {
            dialogs.set(i, original[order[i]]);
        }
        dialogs.sort(EQUAL);
        return true;
    }

    private static boolean worthSnapshot(ArrayList<TLGen_Dialog> dialogs, boolean filterOrder, KeySource source) {
        // TimSort is strong on already/nearly sorted and reversed runs. Sample
        // adjacent inversions and keep these common cases with the legacy sort.
        // This is only a host-based performance heuristic, never correctness.
        int n = dialogs.size();
        long[] keys = new long[4];
        int inversions = 0, ascending = 0, samples = 64;
        for (int k = 0; k < samples; k++) {
            int i = (int)((long)k * (n - 1) / samples);
            if (!fillKey(dialogs.get(i), filterOrder, source, keys, 0) ||
                    !fillKey(dialogs.get(i+1), filterOrder, source, keys, 2)) return false;
            int comparison = compare(keys,0,1,filterOrder);
            if (comparison > 0) inversions++;
            else if (comparison < 0) ascending++;
        }
        return inversions >= 4 && ascending >= 4;
    }

    private static boolean fillKey(TLGen_Dialog d, boolean filterOrder, KeySource source, long[] keys, int p) {
        if (d == null) return false;
        int pin = filterOrder ? source.filteredPin(d) : d.pinnedNum;
        boolean pinned = filterOrder ? pin != Integer.MIN_VALUE : d.pinned;
        keys[p] = (d instanceof TLGen_Dialog_dialogFolder ? 0 : 2) + (pinned ? 0 : 1);
        keys[p+1] = pinned ? pin : source.date(d);
        return true;
    }

    static int compare(long[] keys,int i,int j,boolean filterOrder) {
        long tier = keys[2*i];
        int c = Long.compare(tier, keys[2*j]);
        if (c != 0) return c;
        return filterOrder && tier % 2 == 0 ?
                Long.compare(keys[2*i+1],keys[2*j+1]) :
                Long.compare(keys[2*j+1],keys[2*i+1]);
    }

    static boolean verify(long[] keys,boolean filterOrder,int[] order) {
        if (keys == null || keys.length % 2 != 0 || keys.length / 2 > MAX_ROWS ||
                order == null || order.length != keys.length/2) return false;
        boolean[] seen = new boolean[order.length];
        int last = -1;
        for (int index : order) {
            if (index < 0 || index >= order.length || seen[index]) return false;
            seen[index] = true;
            long tier = keys[2*index], value = keys[2*index+1];
            if (tier < 0 || tier > 3 || tier % 2 == 0 &&
                    (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE)) return false;
            if (last >= 0) {
                int c = compare(keys,last,index,filterOrder);
                if (c > 0 || c == 0 && last > index) return false;
            }
            last = index;
        }
        return true;
    }
}
