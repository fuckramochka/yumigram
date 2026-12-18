package org.telegram.messenger.yumigram.update;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;

public class ApkChecksTest {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        check(!YumiUpdateApkChecks.permitsVersion(7370, 7371, false), "no release downgrade");
        check(!YumiUpdateApkChecks.permitsVersion(7371, 7371, false), "release still strictly newer");
        check(YumiUpdateApkChecks.permitsVersion(7372, 7371, false), "newer release");
        check(!YumiUpdateApkChecks.permitsVersion(7370, 7371, true), "no Actions downgrade");
        check(YumiUpdateApkChecks.permitsVersion(7371, 7371, true), "verified equal CI code");
        check(YumiUpdateApkChecks.permitsVersion(7372, 7371, true), "newer Actions build");
        check(!YumiUpdateApkChecks.permitsVersion(Long.MIN_VALUE, Long.MAX_VALUE, true), "no subtraction overflow");

        Path fakeApk = Files.createTempFile("yumi-updater-check", ".apk");
        try {
            byte[] bytes = new byte[65539];
            for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) i;
            Files.write(fakeApk, bytes);
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            check(YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length, digest), "matching file");
            check(YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length, digest.toUpperCase()), "uppercase digest");
            check(!YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length + 1L, digest), "unexpected length");
            check(!YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), 1024L * 1024L * 1024L + 1, digest), "bounded size");
            check(!YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length, null), "missing checksum");
            check(!YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length, "not a digest"), "malformed checksum");
            bytes[100] ^= 1;
            Files.write(fakeApk, bytes);
            check(!YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length, digest), "changed file of same size");
            Files.delete(fakeApk);
            check(!YumiUpdateApkChecks.matchesSha256(fakeApk.toFile(), bytes.length, digest), "missing cached file");
        } finally {
            Files.deleteIfExists(fakeApk);
        }
        Path directory = Files.createTempDirectory("yumi-updater-published");
        try {
            String commit = "ab".repeat(20);
            byte[] first = {1, 2, 3}, next = {7, 8, 9};
            String firstDigest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(first));
            String nextDigest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(next));
            File stage = Files.write(Files.createTempFile(directory, "artifact-stage-", ".apk"), first).toFile();
            File published = YumiUpdateApkChecks.publishActionsApk(stage, directory.toFile(), commit, firstDigest, first.length);
            long originalModified = published.lastModified();
            check(!stage.exists() && published.isFile(), "publish removes staging path");
            File duplicate = Files.write(Files.createTempFile(directory, "artifact-stage-", ".apk"), first).toFile();
            check(published.equals(YumiUpdateApkChecks.publishActionsApk(
                    duplicate, directory.toFile(), commit, firstDigest, first.length)), "same digest reuses the APK");
            check(published.lastModified() == originalModified && !duplicate.exists(), "don't overwrite a file open for install");
            File changed = Files.write(Files.createTempFile(directory, "artifact-stage-", ".apk"), next).toFile();
            File other = YumiUpdateApkChecks.publishActionsApk(changed, directory.toFile(), commit, nextDigest, next.length);
            check(!published.equals(other), "same commit with different verified bytes cannot overwrite the prior APK");
            check(YumiUpdateApkChecks.matchesSha256(published, first.length, firstDigest), "prior APK stays intact");
            check(YumiUpdateApkChecks.matchesSha256(other, next.length, nextDigest), "new APK published intact");
            Path outside = Files.createDirectory(directory.resolve("other"));
            File unrelated = Files.write(Files.createTempFile(outside, "artifact-stage-", ".apk"), first).toFile();
            try {
                YumiUpdateApkChecks.publishActionsApk(unrelated, directory.toFile(), commit, firstDigest, first.length);
                throw new AssertionError("must not publish staging from a different directory");
            } catch (IOException expected) {
                check(unrelated.isFile() && YumiUpdateApkChecks.matchesSha256(published, first.length, firstDigest),
                        "reject another directory without altering either file");
            }
            try {
                YumiUpdateApkChecks.publishActionsApk(unrelated, outside.toFile(), "../bad", firstDigest, first.length);
                throw new AssertionError("invalid commit must never become a path");
            } catch (IOException expected) {
                check(unrelated.isFile(), "reject non-hex commit without moving the staging file");
            }
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
        System.out.println("Actions APK version and file checks: " + assertions + " passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        assertions++;
    }
}
