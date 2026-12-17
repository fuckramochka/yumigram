package org.telegram.messenger;

import java.util.Map;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

/** A speculative request never joins or mutates an existing foreground transfer. */
final class FilePrefetchGate {
    private FilePrefetchGate() {}

    /** Call on FileLoader's operation queue; UI pending entries can appear from other threads. */
    static <Marker> boolean reserve(String key, Map<String, ?> activeTransfers,
                                    ConcurrentMap<String, Marker> pendingRequests, Supplier<Marker> marker) {
        return !activeTransfers.containsKey(key) && pendingRequests.putIfAbsent(key, marker.get()) == null;
    }
}
