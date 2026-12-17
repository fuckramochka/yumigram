package org.telegram.messenger.yumigram.style;

public final class GlassSurfaceMaterialTest {
    private static void check(boolean passes, String name) {
        if (!passes) throw new AssertionError(name);
    }

    private static int overWhite(int argb) {
        return Math.round((argb & 0xff) * (argb >>> 24) / 255f + 255 - (argb >>> 24));
    }

    private static double lum(int grey) {
        double x = grey / 255d;
        return x < .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4);
    }

    public static void main(String[] args) {
        int count = 0;
        for (int api : new int[]{24, 26, 29, 30, 31, 36}) {
            for (int flags = 0; flags < 16; flags++) {
                boolean translucent = GlassSurfaceMaterial.useTranslucency(api, (flags & 1) != 0,
                        (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
                check(translucent == (api >= 31 && flags == 7), "capabilities and settings");
                for (int color : new int[]{0xff343434, 0xffeeeeee, 0x00343434}) {
                    for (boolean message : new boolean[]{false, true}) {
                        int actual = GlassSurfaceMaterial.resolve(color, message, translucent);
                        check((actual & 0xffffff) == (color & 0xffffff), "RGB remains theme-owned");
                        int alpha = !translucent ? 255 : color >>> 24 == 0 ? 0 : message ? 198 : 173;
                        check(actual >>> 24 == alpha, "legacy effect alpha / opaque fallback");
                        count++;
                    }
                }
            }
        }
        // Actual default list/tint theme colors: compare old row paint's alpha
        // with the revised immutable pixel for the same underlying theme.
        int oldRow = GlassSurfaceMaterial.dialogRowFill(0xffdbdbdb, 0xffffffff, true);
        int fixedRow = GlassSurfaceMaterial.dialogRowFill(0xffdbdbdb, 0xffffffff, false);
        check(oldRow == 0x56dbdbdb && fixedRow == 0xfff3f3f3, "live tint / solid row");
        check(overWhite(oldRow) == overWhite(fixedRow), "same shade over normal list white");
        for (int themeBase : new int[]{0xffffffff, 0xff181818, 0xfff0e6d2}) {
            for (int flags = 0; flags < 16; flags++) {
                for (int api : new int[]{24, 30, 31}) {
                    boolean live = GlassSurfaceMaterial.useTranslucency(api, (flags & 1) != 0,
                            (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
                    int fill = GlassSurfaceMaterial.dialogRowFill(0xffdbdbdb, themeBase, live);
                    check((fill >>> 24) == (live ? 86 : 255), "row opacity across support / policy");
                    count++;
                }
            }
        }
        System.out.printf("Default row: old paint %08x, opaque fallback %08x%n", oldRow, fixedRow);
        // A bright list row scrolling under a dark chip changes its old background.
        int old = GlassSurfaceMaterial.resolve(0xff343434, false, true);
        int fixed = GlassSurfaceMaterial.resolve(0xff343434, false, false);
        double oldContrast = (lum(192) + .05) / (lum(overWhite(old)) + .05);
        double fixedContrast = (lum(192) + .05) / (lum(overWhite(fixed)) + .05);
        check(oldContrast < 4.5 && fixedContrast >= 4.5, "example text stays readable over a bright row");
        System.out.printf("PASS %d production policy/pixel checks; illustrative contrast %.2f -> %.2f%n",
                count, oldContrast, fixedContrast);
    }
}
