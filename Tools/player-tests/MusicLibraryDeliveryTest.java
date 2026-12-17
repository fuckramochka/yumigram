package org.telegram.ui.music;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class MusicLibraryDeliveryTest {
    public static void main(String[] args) {
        var worker = new ArrayDeque<Runnable>();
        var ui = new ArrayDeque<Runnable>();
        var active = new AtomicBoolean(true);
        var reads = new AtomicInteger();
        var delivered = new AtomicInteger();

        Runnable request = () -> MusicLibraryDelivery.collect(worker::add, ui::add, active::get,
                reads::incrementAndGet, delivered::set);
        request.run();
        require(reads.get() == 0 && delivered.get() == 0, "caller receives control before disk read");
        worker.remove().run();
        require(reads.get() == 1 && delivered.get() == 0, "gather on disk worker before posting UI");
        ui.remove().run();
        require(delivered.get() == 1, "current results delivered");

        request.run();
        active.set(false);
        worker.remove().run();
        require(reads.get() == 1 && ui.isEmpty(), "logout before disk work aborts collection");

        active.set(true);
        request.run();
        worker.remove().run();
        active.set(false);
        ui.remove().run();
        require(reads.get() == 2 && delivered.get() == 1, "logout after disk work rejects stale delivery");
        System.out.println("MusicLibraryDeliveryTest: 5 checks passed");
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
