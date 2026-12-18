#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/ProfileTabStoreTest.java" <<'JAVA'
package org.telegram.ui;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ProfileTabStoreTest {
    static int assertions;
    static void check(boolean test) {
        if (!test) throw new AssertionError("Assertion " + (assertions + 1));
        assertions++;
    }
    public static void main(String[] args) throws Exception {
        Path dir = Paths.get(args[0]);
        ProfileTabDiskStore store = new ProfileTabDiskStore(dir.toFile());
        Map<Long,Integer> initial = Map.of(12L, 0, -12L, 15);
        check(store.read(2,100).isEmpty());
        store.replace(2,100,initial);
        check(new ProfileTabDiskStore(dir.toFile()).read(2,100).equals(initial));
        check(store.read(2,101).isEmpty());
        check(store.read(3,100).isEmpty());
        try { store.replace(2,100,Map.of(12L, 65537)); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { check(store.read(2,100).equals(initial)); }
        Map<Long,Integer> full = new LinkedHashMap<>();
        for (long n=1; n<=32; n++) full.put(n, 4);
        store.replace(2,100,full);
        check(store.read(2,100).equals(full));
        full.put(33L, 4);
        try { store.replace(2,100,full); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { check(store.read(2,100).size() == 32); }
        store.replace(2,101,Map.of(12L, 8));
        check(store.read(2,100).isEmpty());
        check(store.read(2,101).equals(Map.of(12L,8)));
        Path file = dir.resolve("yumi-profile-tabs-2.bin");
        byte[] valid = Files.readAllBytes(file);
        Files.copy(file,dir.resolve("yumi-profile-tabs-3.bin"));
        check(store.read(3,101).isEmpty()); // Header binds same owner to slot too.
        Files.write(file, Arrays.copyOf(valid, valid.length - 1));
        check(store.read(2,101).isEmpty());
        Files.write(file, Arrays.copyOf(valid, valid.length + 1));
        check(store.read(2,101).isEmpty());
        System.out.println("profile tab disk store: " + assertions + " assertions passed");
    }
}
JAVA
mkdir "$tmp/data"
javac -d "$tmp" "$tmp/ProfileTabStoreTest.java" TMessagesProj/src/main/java/org/telegram/ui/ProfileTabDiskStore.java
java -cp "$tmp" org.telegram.ui.ProfileTabStoreTest "$tmp/data"
