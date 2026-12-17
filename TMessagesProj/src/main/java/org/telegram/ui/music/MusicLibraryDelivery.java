package org.telegram.ui.music;

import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Performs disk-backed library collection off the UI queue and rejects stale delivery. */
final class MusicLibraryDelivery {
    private MusicLibraryDelivery() {}

    static <T> void collect(Executor worker, Executor ui, BooleanSupplier active,
                            Supplier<T> load, Consumer<T> deliver) {
        worker.execute(() -> {
            if (!active.getAsBoolean()) return;
            T result = load.get();
            ui.execute(() -> {
                if (active.getAsBoolean()) deliver.accept(result);
            });
        });
    }
}
