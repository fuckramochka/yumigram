package org.telegram.messenger.yumigram.update;

public final class PatchInstallPolicyTest {
    private static int tests;
    private static void check(boolean value) {
        tests++;
        if (!value) throw new AssertionError("Patch policy check " + tests);
    }
    private static boolean test(String target, long version, int sdk, boolean signer, boolean single, boolean abi) {
        return YumiPatchInstallPolicy.accepts("me.yumigram.app.web", target, 73719, version, sdk, 36, signer, single, abi);
    }
    public static void main(String[] args) {
        check(test("me.yumigram.app.web", 73719, 24, true, true, true));
        check(test("me.yumigram.app.web", 73720, 24, true, true, true));
        check(!test("me.yumigram.app.web", 73718, 24, true, true, true));
        check(!test("me.yumigram.app.beta", 73720, 24, true, true, true));
        check(!test(null, 73720, 24, true, true, true));
        check(!test("me.yumigram.app.web", 73720, 37, true, true, true));
        check(!test("me.yumigram.app.web", 73720, 0, true, true, true));
        check(!test("me.yumigram.app.web", 73720, 24, false, true, true));
        check(!test("me.yumigram.app.web", 73720, 24, true, false, true));
        check(!test("me.yumigram.app.web", 73720, 24, true, true, false));
        check(!YumiPatchInstallPolicy.accepts("", "", 1, 1, 24, 36, true, true, true));
        check(!YumiPatchInstallPolicy.accepts("a", "a", -1, 0, 24, 36, true, true, true));
        System.out.println("PASS " + tests + " local APK patch admission checks");
    }
}
