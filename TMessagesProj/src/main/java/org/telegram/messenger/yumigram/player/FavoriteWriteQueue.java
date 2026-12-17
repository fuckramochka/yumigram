package org.telegram.messenger.yumigram.player;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Keeps the latest desired state for each on-disk owner/document until its write completes. */
final class FavoriteWriteQueue {
    enum Result { APPLIED, FAILED, SUPERSEDED }

    record Key(long owner, long document) {}
    private static final class Request {
        final Key key;
        final boolean desired;

        Request(Key key, boolean desired) {
            this.key = key;
            this.desired = desired;
        }
    }

    private final Map<Key, Request> pending = new HashMap<>();
    private final Object disk = new Object();

    synchronized Boolean pending(Key key) {
        Request request = pending.get(key);
        return request == null ? null : request.desired;
    }

    private synchronized Request request(Key key, boolean desired) {
        Request request = new Request(key, desired);
        pending.put(key, request);
        return request;
    }

    void enqueue(Executor executor, Key key, boolean desired, BooleanSupplier valid,
                 BooleanSupplier write, Consumer<Result> completion) {
        Request request = request(key, desired);
        try {
            executor.execute(() -> completion.accept(apply(request, valid, write)));
        } catch (java.util.concurrent.RejectedExecutionException error) {
            if (complete(request)) completion.accept(Result.FAILED);
        }
    }

    private Result apply(Request request, BooleanSupplier valid, BooleanSupplier write) {
        return withDisk(() -> {
            synchronized (this) {
                if (pending.get(request.key) != request) return Result.SUPERSEDED;
            }
            boolean success = false;
            boolean latest;
            try {
                success = valid.getAsBoolean() && write.getAsBoolean();
            } finally {
                latest = complete(request);
            }
            return !latest ? Result.SUPERSEDED : success ? Result.APPLIED : Result.FAILED;
        });
    }

    private synchronized boolean complete(Request request) {
        return pending.remove(request.key, request);
    }

    <T> T withDisk(Supplier<T> task) {
        synchronized (disk) {
            return task.get();
        }
    }
}
