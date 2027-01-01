package org.telegram.ui;

import org.telegram.messenger.yumigram.style.InterfaceStyle;

public class OrbitSessionAudit {
    static int checks;
    static void yes(boolean pass, String why) { checks++; if (!pass) throw new AssertionError(why); }
    public static void main(String... args) {
        InterfaceStyle baseline = InterfaceStyle.STANDARD_TELEGRAM;
        for (int account = 0; account < 16; account++) for (InterfaceStyle style : InterfaceStyle.values()) {
            YumiDepthOrbitSession s = new YumiDepthOrbitSession();
            s.bindOwner(account, 21, style);
            yes(s.depth() == 0 && s.scope() == YumiDepthOrbitSession.Scope.ROOT, "root owner bound");
            s.select(0, 3);
            s.openScope(YumiDepthOrbitSession.Scope.FUNCTIONS, style);
            yes(s.depth() == 1 && s.scope() == YumiDepthOrbitSession.Scope.FUNCTIONS, "functions layer");
            s.select(4, 5);
            s.select(-1, 5); s.select(5, 5);
            yes(s.selectedIndex() == 4, "functions bounds");
            s.closeScope();
            yes(s.depth() == 0 && s.selectedIndex() == 0, "root remembers function selection");
            s.select(1, 3);
            s.openScope(YumiDepthOrbitSession.Scope.VISUAL, style);
            s.select(1, 6);
            s.openScope(YumiDepthOrbitSession.Scope.STYLES, style);
            yes(s.depth() == 2 && s.scope() == YumiDepthOrbitSession.Scope.STYLES, "style nested open");
            yes(YumiDepthOrbitSession.STYLES[s.selectedIndex()] == style, "actual style foreground");
            for (int i = 0; i < 4; i++) {
                s.select(i, 4);
                yes(s.selectedIndex() == i, "stable style selection");
                InterfaceStyle candidate = YumiDepthOrbitSession.STYLES[i];
                InterfaceStyle target = s.nestedToggleTarget(i, style);
                yes(target == (candidate == style ? baseline : candidate), "exclusive apply/revert");
            }
            int prior = s.selectedIndex();
            s.select(-1, 4); s.select(4, 4);
            yes(s.selectedIndex() == prior, "style stale indices ignored");
            s.closeScope();
            yes(s.depth() == 1 && s.selectedIndex() == 1, "style back restores visual");
            s.select(5, 6);
            s.closeScope();
            yes(s.depth() == 0 && s.selectedIndex() == 1, "visual back restores root");
            s.openScope(YumiDepthOrbitSession.Scope.FUNCTIONS, style);
            yes(s.selectedIndex() == 4, "independent function selection retained");
            s.closeScope();
            s.select(2, 3);
            s.openScope(YumiDepthOrbitSession.Scope.OTHER, style);
            s.select(5, 6);
            s.bindOwner(account, 21, baseline);
            yes(s.depth() == 1 && s.scope() == YumiDepthOrbitSession.Scope.OTHER && s.selectedIndex() == 5,
                "same-owner dashboard rebuild preserves scope and selection");
            s.closeScope();
            s.openScope(YumiDepthOrbitSession.Scope.VISUAL, style);
            yes(s.selectedIndex() == 5, "independent visual choice");
            s.openScope(YumiDepthOrbitSession.Scope.STYLES, style);
            s.select(3, 4);
            s.bindOwner(account, 22, baseline);
            yes(s.depth() == 0 && s.scope() == YumiDepthOrbitSession.Scope.ROOT && s.selectedIndex() == 0,
                "replacement owner retires all layers");
            s.openScope(YumiDepthOrbitSession.Scope.FUNCTIONS, baseline);
            yes(s.selectedIndex() == 0, "replacement owner no function selection leak");
            s.closeScope();
            s.openScope(YumiDepthOrbitSession.Scope.VISUAL, baseline);
            yes(s.selectedIndex() == 0, "replacement owner no visual selection leak");
            s.openScope(YumiDepthOrbitSession.Scope.STYLES, baseline);
            yes(s.selectedIndex() == 0, "replacement owner no stale style leak");
            s.bindOwner((account + 1) % 16, 22, baseline);
            yes(s.depth() == 0 && s.selectedIndex() == 0, "different account resets even same owner id");
            s.closeScope();
            yes(s.depth() == 0, "root close safe");
        }
        System.out.println("PASS " + checks + " actual layered session account/style/navigation assertions");
    }
}
