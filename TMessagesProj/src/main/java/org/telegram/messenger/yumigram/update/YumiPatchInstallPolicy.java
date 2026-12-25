package org.telegram.messenger.yumigram.update;

/** Pure admission rules used after verified byte reconstruction and real Android metadata reads. */
final class YumiPatchInstallPolicy {
    private YumiPatchInstallPolicy() {}

    static boolean accepts(String installedPackage, String targetPackage, long installedVersion,
                           long targetVersion, int minSdk, int deviceSdk, boolean sameSigner,
                           boolean singleApk, boolean compatibleAbi) {
        return installedPackage != null && !installedPackage.isEmpty()
                && installedPackage.equals(targetPackage)
                && installedVersion >= 0 && targetVersion >= installedVersion
                && minSdk > 0 && minSdk <= deviceSdk
                && sameSigner && singleApk && compatibleAbi;
    }
}
