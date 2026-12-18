package org.telegram.ui;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Private bounded store. In Android, the private directory is resolved only on the serial worker.
 */
final class ProfileTabDiskStore {
    private static final int VERSION = 0x59505401;
    private static final int LIMIT = 32;
    private final Supplier<File> directory;

    ProfileTabDiskStore(File noBackupFilesDirectory) {
        this(() -> noBackupFilesDirectory);
    }

    ProfileTabDiskStore(Supplier<File> directory) {
        this.directory = directory;
    }

    private File file(int slot) throws IOException {
        if (slot < 0) throw new IllegalArgumentException("Invalid account slot");
        final File folder;
        try {
            folder = directory.get();
        } catch (RuntimeException unavailable) {
            throw new IOException("Private profile-tab directory is not available", unavailable);
        }
        if (folder == null) throw new IOException("Private profile-tab directory is not available");
        return new File(folder, "yumi-profile-tabs-" + slot + ".bin");
    }

    Map<Long, Integer> read(int slot, long owner) {
        if (owner <= 0) return Collections.emptyMap();
        try (DataInputStream in = new DataInputStream(new FileInputStream(file(slot)))) {
            if (in.readInt() != VERSION || in.readInt() != slot || in.readLong() != owner) {
                return Collections.emptyMap();
            }
            int count = in.readInt();
            if (count < 0 || count > LIMIT) return Collections.emptyMap();
            Map<Long, Integer> tabs = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                long peer = in.readLong();
                int tab = in.readInt();
                if (!valid(peer, tab) || tabs.put(peer, tab) != null) return Collections.emptyMap();
            }
            return in.read() == -1 ? tabs : Collections.emptyMap();
        } catch (IOException ignored) {
            return Collections.emptyMap();
        }
    }

    interface Publisher {
        void publish(File staging, File target) throws IOException;
    }

    static void publish(File staging, File target) throws IOException {
        if (!staging.renameTo(target)) throw new IOException("Cannot replace private profile tabs");
    }

    /** Same-directory replacement ensures readers observe either the previous or full new file. */
    void replace(int slot, long owner, Map<Long, Integer> tabs) throws IOException {
        replace(slot, owner, tabs, ProfileTabDiskStore::publish);
    }

    void replace(int slot, long owner, Map<Long, Integer> tabs, Publisher publisher) throws IOException {
        if (owner <= 0 || tabs.size() > LIMIT) throw new IllegalArgumentException("Invalid snapshot");
        File target = file(slot);
        File staging = File.createTempFile("ypt-" + slot + "-", ".new", target.getParentFile());
        try {
            try (FileOutputStream raw = new FileOutputStream(staging);
                 DataOutputStream out = new DataOutputStream(raw)) {
                out.writeInt(VERSION);
                out.writeInt(slot);
                out.writeLong(owner);
                out.writeInt(tabs.size());
                for (Map.Entry<Long, Integer> tab : tabs.entrySet()) {
                    if (!valid(tab.getKey(), tab.getValue())) throw new IllegalArgumentException("Invalid profile tab");
                    out.writeLong(tab.getKey());
                    out.writeInt(tab.getValue());
                }
                out.flush();
                raw.getFD().sync();
            }
            publisher.publish(staging, target);
        } finally {
            if (staging.exists()) staging.delete();
        }
    }

    static boolean valid(long peer, int tab) {
        return peer != 0 && tab >= 0 && tab <= 15;
    }
}
