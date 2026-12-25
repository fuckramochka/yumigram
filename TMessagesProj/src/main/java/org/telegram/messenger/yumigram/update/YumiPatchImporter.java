package org.telegram.messenger.yumigram.update;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.function.BooleanSupplier;
import java.util.zip.ZipFile;

/** A local differential update is still an ordinary, same-signer APK installation. */
final class YumiPatchImporter {
    private static final String DIRECTORY = "yumi-patch";

    private YumiPatchImporter() {}

    static final class Ready {
        final File apk;
        final long targetSize;
        final String targetSha256;
        final String basePath;
        final long installedVersion;
        final long lastModified;
        private Ready(File apk, YumiDeltaPatch.Result patch, String basePath, long installedVersion) {
            this.apk = apk;
            this.targetSize = patch.targetSize;
            this.targetSha256 = patch.targetSha256;
            this.basePath = basePath;
            this.installedVersion = installedVersion;
            this.lastModified = apk.lastModified();
        }
        boolean stillCurrent(Context context) {
            try {
                PackageInfo installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
                return installed.applicationInfo != null && singleApk(installed)
                        && basePath.equals(installed.applicationInfo.sourceDir)
                        && version(installed) == installedVersion && apk.isFile()
                        && apk.length() == targetSize && apk.lastModified() == lastModified;
            } catch (Exception ignored) {
                return false;
            }
        }
    }

    private static boolean singleApk(PackageInfo info) {
        ApplicationInfo app = info.applicationInfo;
        return app != null && (info.splitNames == null || info.splitNames.length == 0)
                && (app.splitSourceDirs == null || app.splitSourceDirs.length == 0);
    }

    private static long version(PackageInfo info) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? info.getLongVersionCode() : info.versionCode;
    }

    static Ready prepare(Context context, InputStream input, BooleanSupplier cancelled) throws IOException {
        File staging = null;
        File published = null;
        try {
            PackageManager pm = context.getPackageManager();
            String packageName = context.getPackageName();
            int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo installed = pm.getPackageInfo(packageName, flags);
            if (installed.applicationInfo == null || !singleApk(installed)) {
                throw new IOException("Patch requires a single installed APK");
            }
            String basePath = installed.applicationInfo.sourceDir;
            if (basePath == null) throw new IOException("Installed APK unavailable");
            File root = context.getCacheDir().getCanonicalFile();
            File directory = new File(root, DIRECTORY);
            if ((!directory.isDirectory() && !directory.mkdir())
                    || !directory.getCanonicalFile().equals(directory)) {
                throw new IOException("Patch staging unavailable");
            }
            YumiDeltaPatch.Result patch = YumiDeltaPatch.apply(new File(basePath), input, directory, cancelled);
            staging = patch.stagedFile;
            if (cancelled.getAsBoolean() || patch.baseSha256.equals(patch.targetSha256)) {
                throw new IOException("Patch cancelled or unchanged");
            }
            // A real APK suffix is required by some Android archive parsers. Keep the
            // unique result private until signatures/compatibility have been validated.
            published = File.createTempFile("yumi-patch-", ".apk", directory);
            if (!staging.renameTo(published)) throw new IOException("Patch publication failed");
            // PM verifies archive signing metadata; Android's actual package installer
            // verifies full APK signing, compatibility and the upgrade again at install.
            PackageInfo target = pm.getPackageArchiveInfo(published.getAbsolutePath(), flags);
            if (target == null || target.applicationInfo == null
                    || !YumiUpdateManager.hasMatchingSigner(installed, target)
                    || !YumiPatchInstallPolicy.accepts(packageName, target.packageName,
                    version(installed), version(target), target.applicationInfo.minSdkVersion,
                    Build.VERSION.SDK_INT, true, singleApk(target),
                    hasCompatibleNativeLibrary(published))) {
                throw new IOException("Incompatible or unsigned update");
            }
            if (cancelled.getAsBoolean()) throw new IOException("Cancelled");
            Ready result = new Ready(published, patch, basePath, version(installed));
            if (cancelled.getAsBoolean() || !result.stillCurrent(context)) throw new IOException("Base changed");
            published = null;
            return result;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IOException("Installed APK unavailable", e);
        } finally {
            if (staging != null) staging.delete();
            if (published != null) published.delete();
        }
    }

    private static boolean hasCompatibleNativeLibrary(File apk) throws IOException {
        HashSet<String> supported = new HashSet<>();
        java.util.Collections.addAll(supported, Build.SUPPORTED_ABIS);
        try (ZipFile zip = new ZipFile(apk)) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || !name.startsWith("lib/") || !name.endsWith(".so")) continue;
                int end = name.indexOf('/', 4);
                if (end > 4 && supported.contains(name.substring(4, end)) && entry.getSize() > 0) return true;
            }
        }
        return false;
    }
}
