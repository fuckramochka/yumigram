package org.telegram.ui;

/** Presentation state only: no account, database, preferences or Android UI. */
public final class SettingsPresentationAudit {
    private static int checks;
    private static void yes(boolean condition, String what) {
        checks++;
        if (!condition) throw new AssertionError(what);
    }
    private static void display(YumiSettingsPresentation p, boolean list, boolean search, String why) {
        yes(p.isListMode() == list, why + " persistent in-session mode");
        yes(p.isSearchOpen() == search, why + " temporary search state");
        yes(p.showOrbit() == (!list && !search), why + " orbit visibility");
        yes(p.showDashboard() == !search, why + " dashboard visibility");
        yes(p.showRows() == (list || search), why + " row visibility");
        yes(!p.showOrbit() || (p.showDashboard() && !p.showRows()), why + " no duplicate fallback in orbit");
        yes(!p.isSearchOpen() || (!p.showDashboard() && p.showRows()), why + " search owns list only");
    }
    public static void main(String... ignored) {
        for (int account = 0; account < 16; account++) {
            for (long owner : new long[]{1L, 42L, Long.MAX_VALUE}) {
                for (boolean list : new boolean[]{false,true}) {
                    for (boolean search : new boolean[]{false,true}) {
                        YumiSettingsPresentation p = new YumiSettingsPresentation();
                        p.bindOwner(account, owner);
                        display(p, false, false, "new owner defaults orbit");
                        p.setListMode(list); p.setSearchOpen(search);
                        display(p,list,search,"requested mode");
                        p.setSearchOpen(false); display(p,list,false,"collapse restores previous mode");
                        p.setSearchOpen(true); display(p,list,true,"empty search hides dashboard");
                        yes(!p.setListMode(!list),"search cannot change preferred mode");
                        display(p,list,true,"blocked mode change preserves search");
                        p.bindOwner(account,owner); display(p,list,false,"same owner recreation preserves mode but clears temporary search");
                        p.setSearchOpen(false); display(p,list,false,"recreated toolbar clear restores previous mode");
                        p.setListMode(!list); display(p,!list,false,"explicit mode switch");
                        p.setListMode(!list); display(p,!list,false,"duplicate mode switch safe");
                        p.setSearchOpen(true); p.setSearchOpen(true); display(p,!list,true,"duplicate expansion safe");
                        p.setSearchOpen(false); p.setSearchOpen(false); display(p,!list,false,"duplicate collapse safe");
                        p.setSearchOpen(true);
                        p.bindOwner(account, owner + 1L); display(p,false,false,"replacement owner drops mode and search");
                        p.setListMode(true); p.setSearchOpen(true);
                        p.bindOwner((account + 1) % 16, owner + 1L); display(p,false,false,"replacement account drops mode and search");
                    }
                }
            }
        }
        System.out.println("PASS " + checks + " actual Yumior presentation/account/mode assertions");
    }
}
