#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/ProfileTabPersistenceTest.java" <<'JAVA'
package org.telegram.ui;
import java.io.File;
import java.util.*;
import java.util.concurrent.Executor;

public final class ProfileTabPersistenceTest {
    static class Worker implements Executor {
        final Deque<Runnable> tasks = new ArrayDeque<>();
        public void execute(Runnable task) { tasks.add(task); }
        void run() { tasks.remove().run(); }
        void drain() { while (!tasks.isEmpty()) run(); }
    }
    static int assertions;
    static void check(boolean b) { if (!b) throw new AssertionError(assertions + 1); assertions++; }
    public static void main(String[] args) throws Exception {
        ProfileTabDiskStore disk = new ProfileTabDiskStore(new File(args[0]));
        disk.replace(1, 11, Map.of(100L, 3, 101L, 4));
        Worker worker = new Worker();
        ProfileTabPersistence p = new ProfileTabPersistence(disk, worker);
        p.choose(1, 11, 100, 1); // no active owner
        check(worker.tasks.isEmpty());
        p.activate(1, 11);
        check(p.initialTab(1, 11, 100) == -1); // no disk read on construction
        p.choose(1, 11, 100, 5);
        check(p.initialTab(1, 11, 100) == 5);
        check(disk.read(1, 11).get(100L) == 3); // choose did not write inline
        worker.run();
        check(p.initialTab(1, 11, 100) == 5);
        check(p.initialTab(1, 11, 101) == 4);
        worker.drain();
        check(disk.read(1, 11).get(100L) == 5);
        p.choose(1, 11, 100, 6);
        p.invalidate(1, 11);
        p.activate(1, 22);
        p.invalidate(1, 11); // stale old owner's logout must not close replacement
        p.choose(1, 22, 100, 9);
        worker.run(); // old owner write rejected before disk
        check(disk.read(1, 11).get(100L) == 5);
        worker.drain();
        check(p.initialTab(1, 11, 100) == -1);
        check(p.initialTab(1, 22, 100) == 9);
        check(disk.read(1, 11).isEmpty());
        p.invalidate(1, 22);
        p.activate(1, 11);
        p.invalidate(1, 11);
        p.activate(1, 11); // same viewer, newer generation
        p.choose(1, 11, 100, 7);
        worker.drain();
        check(p.initialTab(1, 11, 100) == 7);
        check(disk.read(1, 11).get(100L) == 7);
        p.choose(1, 11, 100, 1);
        p.choose(1, 11, 100, 2);
        worker.tasks.removeLast().run(); // newer commit beats older queued revision
        worker.drain();
        check(disk.read(1, 11).get(100L) == 2);
        final long[] active = {33};
        final int[] directoryReads = {0};
        final ProfileTabDiskStore realGateDisk = new ProfileTabDiskStore(() -> {
            directoryReads[0]++;
            return new File(args[0]);
        });
        disk.replace(2, 33, Map.of(108L, 3));
        Worker guardedWorker = new Worker();
        ProfileTabPersistence guarded = new ProfileTabPersistence(realGateDisk, guardedWorker, slot -> active[0]);
        guarded.activate(2, 33);
        check(directoryReads[0] == 0); // activation never resolves the local folder inline
        guarded.choose(2, 33, 108, 8);
        check(guarded.initialTab(2, 33, 108) == 8);
        active[0] = 44; // actual account changed even before the UI invalidation callback
        check(guarded.initialTab(2, 33, 108) == -1);
        guardedWorker.drain();
        check(directoryReads[0] == 0);
        check(disk.read(2, 33).get(108L) == 3);
        guarded.activate(2, 44);
        guardedWorker.drain();
        check(guarded.initialTab(2, 44, 108) == -1);
        guarded.choose(2, 44, 108, 6);
        guardedWorker.drain();
        check(disk.read(2, 44).get(108L) == 6);
        var full = new LinkedHashMap<Long,Integer>();
        for (long peer = 1; peer <= 32; peer++) full.put(peer, 3);
        disk.replace(3, 66, full);
        Worker lruWorker = new Worker();
        ProfileTabPersistence lru = new ProfileTabPersistence(disk, lruWorker, slot -> 66);
        lru.activate(3, 66);
        lruWorker.drain();
        lru.choose(3, 66, 100, 4);
        for (long peer = 2; peer <= 32; peer++) check(lru.initialTab(3, 66, peer) == 3);
        lru.choose(3, 66, 101, 5);
        check(lru.initialTab(3, 66, 100) == -1);
        lruWorker.drain();
        check(!disk.read(3, 66).containsKey(100L));
        System.out.println("profile tab async persistence: " + assertions + " assertions passed");
    }
}
JAVA
mkdir "$tmp/data"
javac -d "$tmp" "$tmp/ProfileTabPersistenceTest.java" TMessagesProj/src/main/java/org/telegram/ui/ProfileTab{DiskStore,Persistence}.java
java -cp "$tmp" org.telegram.ui.ProfileTabPersistenceTest "$tmp/data"
