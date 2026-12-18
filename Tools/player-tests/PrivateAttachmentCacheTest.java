package org.telegram.messenger.yumigram.storage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public final class PrivateAttachmentCacheTest {
    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("private-cache-check");
        try {
            File cache = Files.createDirectory(root.resolve("app_cache")).toFile();
            File ext = Files.createDirectory(root.resolve("app_external_cache")).toFile();
            File exported = Files.createDirectory(root.resolve("public_downloads")).toFile();
            String name = "4_329327104.ogg";
            Path publicCopy = Files.writeString(exported.toPath().resolve(name), "downloaded");
            Path actual = Files.writeString(cache.toPath().resolve(name), "cached");
            require(PrivateAttachmentCache.find(cache, name, cache, ext).equals(actual.toFile()));
            require(PrivateAttachmentCache.find(exported, name, cache, ext) == null);
            require(PrivateAttachmentCache.find(cache, "../public_downloads/" + name, cache, ext) == null);
            require(PrivateAttachmentCache.find(cache, "/tmp/" + name, cache, ext) == null);
            require(PrivateAttachmentCache.find(cache, name + ".enc", cache, ext) == null);
            require(PrivateAttachmentCache.find(cache, "1_3.mp4", cache, ext) == null);
            require(PrivateAttachmentCache.find(cache, name, cache, ext).delete());
            require(Files.readString(publicCopy).equals("downloaded"));
            Files.createSymbolicLink(actual, publicCopy);
            require(PrivateAttachmentCache.find(cache, name, cache, ext) == null);
            require(PrivateAttachmentCache.find(cache, ".nomedia", cache, ext) == null);
            Path externalCacheCopy = Files.writeString(ext.toPath().resolve(name), "cached");
            require(PrivateAttachmentCache.find(ext, name, cache, ext).equals(externalCacheCopy.toFile()));
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path entry : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(entry);
            }
        }
        System.out.println("Private attachment cache: 11 file-ownership, symlink and preserved-export checks passed");
    }

    private static void require(boolean passes) {
        if (!passes) throw new AssertionError();
    }
}
