package org.telegram.messenger;

import java.util.concurrent.ConcurrentHashMap;

public final class FilePrefetchGateTest {
    public static void main(String[] args) {
        var active = new ConcurrentHashMap<String, Object>();
        var pending = new ConcurrentHashMap<String, Object>();
        var transfer = new Object();
        var foreground = new Object();
        var prefetch = new Object();

        active.put("manual", transfer);
        pending.put("manual", foreground);
        require(!FilePrefetchGate.reserve("manual", active, pending, () -> prefetch)
                && pending.get("manual") == foreground && active.get("manual") == transfer,
                "active manual transfer keeps its pending marker and data");
        active.put("stream", transfer);
        require(!FilePrefetchGate.reserve("stream", active, pending, () -> prefetch)
                && !pending.containsKey("stream") && active.get("stream") == transfer,
                "active streams are protected even without a UI marker");

        pending.put("already-queued", foreground);
        require(!FilePrefetchGate.reserve("already-queued", active, pending, () -> prefetch)
                && pending.get("already-queued") == foreground, "queued explicit download is not joined");
        require(!FilePrefetchGate.reserve("new-ui-race", active, pending, () -> {
            pending.put("new-ui-race", foreground);
            return prefetch;
        }) && pending.get("new-ui-race") == foreground, "foreground reservation between lookups wins");

        require(FilePrefetchGate.reserve("idle", active, pending, () -> prefetch)
                && pending.get("idle") == prefetch, "idle track starts in background");
        require(!FilePrefetchGate.reserve("idle", active, pending, Object::new), "duplicate prefetch is rejected");
        pending.put("idle", foreground);
        require(!FilePrefetchGate.reserve("idle", active, pending, () -> prefetch)
                && pending.get("idle") == foreground, "foreground upgrade stays authoritative");
        System.out.println("FilePrefetchGateTest: 7 checks passed");
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
