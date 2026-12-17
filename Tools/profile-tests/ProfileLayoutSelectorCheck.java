import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.ProfileLayoutSelector;

import static org.telegram.messenger.yumigram.style.ProfileLayoutSelector.Layout.*;

public final class ProfileLayoutSelectorCheck {
    private static void expect(ProfileLayoutSelector.Layout expected, InterfaceStyle style,
                               long user, long chat, boolean topic, boolean enabled, String scenario) {
        var actual = ProfileLayoutSelector.select(style, user, chat, topic, enabled);
        if (actual != expected) {
            throw new AssertionError(style + ": " + scenario + " expected " + expected + " but got " + actual);
        }
    }

    private static void check(boolean actual, boolean expected, String label) {
        if (actual != expected) {
            throw new AssertionError(label + " expected " + expected + " but got " + actual);
        }
    }

    public static void main(String[] args) {
        for (InterfaceStyle style : InterfaceStyle.values()) {
            expect(USER_V2, style, 42, 0, false, true, "user toggle on");
            expect(LEGACY, style, 42, 0, false, false, "user toggle off");
            var chatLayout = style == InterfaceStyle.STANDARD_TELEGRAM ? LEGACY : VARIANT_CHAT;
            for (boolean enabled : new boolean[]{false, true}) {
                expect(chatLayout, style, 0, 321, false, enabled, "ordinary chat unchanged");
                expect(LEGACY, style, 0, 321, true, enabled, "forum topic preserved");
                expect(LEGACY, style, 42, 321, true, enabled, "topic wins over user");
                expect(LEGACY, style, 0, 0, false, enabled, "no peer");
            }
        }
        for (var layout : ProfileLayoutSelector.Layout.values()) {
            boolean userV2 = layout == USER_V2;
            check(ProfileLayoutSelector.useUserV2Actions(layout), userV2, "action rendering " + layout);
            check(ProfileLayoutSelector.allowGiftOrbits(42, false, layout), userV2, "user gift orbits " + layout);
            check(ProfileLayoutSelector.allowGiftOrbits(42, true, layout), false, "bot gift orbits " + layout);
            check(ProfileLayoutSelector.allowGiftOrbits(0, false, layout), true, "chat owns prior eligibility " + layout);
        }
        System.out.println("52 profile cases passed: layouts, action row and gift-orbit projections.");
    }
}
