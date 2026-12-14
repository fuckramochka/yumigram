package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** Convert between the player's index direction and the top-to-bottom UI order. */
public final class MusicQueueOrder {
    private MusicQueueOrder() {}

    public static <T> ArrayList<T> copy(List<T> items, boolean forward) {
        ArrayList<T> result = new ArrayList<>(items);
        if (!forward) Collections.reverse(result);
        return result;
    }

    /** The same Telegram document can have different wrappers in the library and player. */
    public static <T> boolean insertNext(List<T> queue, T current, T next, Function<T, String> key) {
        String id = key.apply(next);
        if (id.equals(key.apply(current)) || !queue.contains(current)) return false;
        queue.removeIf(item -> id.equals(key.apply(item)));
        queue.add(queue.indexOf(current) + 1, next);
        return true;
    }
}
