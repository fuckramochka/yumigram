package org.telegram.ui.music;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ArtworkImportCheck {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    /** Asymmetric stored pixels; Android createBitmap normalizes the transformed bounds. */
    private static String correctedCorners(float[] matrix) {
        char[] labels = {'A', 'B', 'C', 'D'};
        if (matrix == null) return new String(labels);
        int[][] coordinates = {{0, 0}, {31, 0}, {0, 17}, {31, 17}};
        var mapped = new int[4][2];
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            var p = coordinates[i];
            mapped[i][0] = Math.round(matrix[0] * p[0] + matrix[1] * p[1]);
            mapped[i][1] = Math.round(matrix[3] * p[0] + matrix[4] * p[1]);
            minX = Math.min(minX, mapped[i][0]);
            minY = Math.min(minY, mapped[i][1]);
        }
        var result = new char[4];
        for (int i = 0; i < 4; i++) {
            int at = (mapped[i][0] == minX ? 0 : 1) + (mapped[i][1] == minY ? 0 : 2);
            result[at] = labels[i];
        }
        return new String(result);
    }

    private static void orientation() {
        String[] expected = {"ABCD", "BADC", "DCBA", "CDAB", "ACBD", "CADB", "DBCA", "BDAC"};
        for (int exif = 1; exif <= expected.length; exif++) {
            check(correctedCorners(ArtworkImport.orientationMatrix(exif)).equals(expected[exif - 1]),
                    "rotated or mirrored EXIF " + exif);
        }
        System.out.println("EXIF 6 (portrait JPEG): old unrotated ABCD -> corrected CADB; all 8 EXIF cases passed");
    }

    private static void sample() throws Exception {
        check(ArtworkImport.sampleSize(1536, 1024) == 1, "preserve a fitting bitmap");
        check(ArtworkImport.sampleSize(1537, 1024) == 2, "sample immediately above cap");
        check(ArtworkImport.sampleSize(3073, 1024) == 4, "ceil division must never request a 1537px decode");
        check(ArtworkImport.sampleSize(256, 4096) == 4, "portrait sampled too");
        for (int[] bounds : new int[][]{{0, 96}, {-1, 800}, {70000, 16}, {24000, 24000}}) {
            try {
                ArtworkImport.sampleSize(bounds[0], bounds[1]);
                throw new AssertionError("invalid/hostile bounds accepted");
            } catch (IOException expected) {}
        }
    }

    private static void replacement() throws Exception {
        Path dir = Files.createTempDirectory("yumi-artwork-test");
        try {
            for (String extension : new String[]{".jpg", ".lrc"}) {
                File dest = dir.resolve("cover" + extension).toFile();
                Files.writeString(dest.toPath(), "previous");
                ArtworkImport.Replace move = (staged, target) ->
                        Files.move(staged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                                StandardCopyOption.REPLACE_EXISTING);
                try {
                    ArtworkImport.write(dest, out -> {
                        out.write("partial".getBytes(StandardCharsets.UTF_8));
                        throw new IOException("unreadable or corrupt input");
                    }, move);
                    throw new AssertionError("failed encoding appeared successful");
                } catch (IOException expected) {}
                check(Files.readString(dest.toPath()).equals("previous"), "encoding error preserves " + extension);
                try {
                    ArtworkImport.write(dest, out -> out.write(42), (staged, target) -> {
                        throw new IOException("replacement failed or account changed");
                    });
                    throw new AssertionError("failed replacement appeared successful");
                } catch (IOException expected) {}
                check(Files.readString(dest.toPath()).equals("previous"), "rename error preserves " + extension);
                check(dir.toFile().list().length == 1, "failed stage is cleaned");
                ArtworkImport.write(dest, out -> out.write("replaced".getBytes(StandardCharsets.UTF_8)), move);
                check(Files.readString(dest.toPath()).equals("replaced"), "valid atomically replaces " + extension);
                check(dir.toFile().list().length == 1, "no stage file after success");
                Files.delete(dest.toPath());
            }
        } finally {
            try (var files = Files.list(dir)) {
                for (Path child : files.toList()) Files.deleteIfExists(child);
            }
            Files.deleteIfExists(dir);
        }
    }

    public static void main(String[] args) throws Exception {
        orientation();
        sample();
        replacement();
        System.out.println("Cover sampling boundaries and atomic JPEG/LRC replace/abort passed");
    }
}
