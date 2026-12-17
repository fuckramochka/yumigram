package org.telegram.messenger.yumigram.style;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;

public final class YumiSpaceNavigationTest {
    private static int checked;

    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
        checked++;
    }

    private static int selection(int[] order, int[] ids, int selected, boolean... selectable) {
        return YumiSpaceNavigation.restore(order, selected, i -> ids[i], i -> selectable[i]);
    }

    private static MessagesController.DialogFilter folder(int id) {
        return new MessagesController.DialogFilter(id);
    }

    public static void main(String[] args) {
        require(selection(new int[] {0, 1, 2}, new int[] {0, 22, 11}, 11, true, true, true) == 2,
                "folder retained when its previous index becomes another folder");
        require(selection(new int[] {0, 2, 1}, new int[] {0, 22, 11}, 11, true, true, true) == 2,
                "local order and adapter index are independent");
        require(selection(new int[] {0, 1, 2}, new int[] {0, 22, 11}, 11, true, true, false) == 0,
                "hiding active space returns to All Chats");
        require(selection(new int[] {1, 0}, new int[] {22, 33}, 11, true, true) == 1,
                "missing default uses first available visible space, in display order");
        require(selection(new int[] {}, new int[] {}, 11) == -1, "no folders is not a synthetic index");
        require(selection(new int[] {0, 1}, new int[] {22, 33}, 11, false, false) == -1, "no eligible spaces");
        require(YumiSpaceNavigation.requested(2, 11, i -> new int[] {0, 22}[i], i -> true) == -1,
                "stale removed popup entry does not switch to the last tab");
        require(YumiSpaceNavigation.requested(2, 22, i -> new int[] {0, 22}[i], i -> i == 0) == -1,
                "hidden, locked or not-yet-rendered popup entry cannot switch");
        require(YumiSpaceNavigation.requested(2, 22, i -> new int[] {0, 22}[i], i -> true) == 1,
                "live named space is selectable");

        require(YumiSpaceNavigation.showTabs(1, false, true), "sole usable Space without All Chats remains reachable");
        require(!YumiSpaceNavigation.showTabs(1, true, false), "only All Chats needs no Space tabs");
        require(!YumiSpaceNavigation.showTabs(0, false, false), "no folders needs no tabs");
        require(!YumiSpaceNavigation.showTabs(1, false, false), "sole locked folder is not a usable Space");
        require(!YumiSpaceNavigation.showTabs(2, false, false), "all locked and no default leaves no navigation choices");
        var accountA = new YumiSpaceNavigation.Owner(0, 101);
        require(accountA.stillOwns(0, 101), "same signed-in owner accepts");
        require(!accountA.stillOwns(1, 202), "same Telegram folder id in another account cannot open");
        require(!accountA.stillOwns(0, 303), "re-used account slot cannot open an old action");
        require(!new YumiSpaceNavigation.Owner(0, 0).stillOwns(0, 0), "pre-login owner not actionable");

        var folders = new ArrayList<>(List.of(folder(0), folder(11), folder(22), folder(33)));
        UserConfig.setOwner(0, 101);
        UserConfig.setOwner(1, 202);
        YumiSpaceLabels.set(0, 11, "  \u202eكتب\nوموسيقى  ");
        YumiSpaceIcons.set(0, 11, "📚");
        YumiSpaceLabels.setVisible(0, 22, false);
        YumiSpaceOrder.setCustomOrder(0, List.of(33, 11, 22, 11, 999), folders);
        YumiSpaceLabels.set(1, 11, "B check");
        YumiSpaceOrder.setCustomOrder(1, List.of(22, 33, 11), folders);
        // Simulate a fresh SharedPreferences instance over the persisted values.
        MessagesController.reopenSettings();
        require(YumiSpaceLabels.get(0, 11, "A original").equals("كتب وموسيقى"), "alias persists and strips bidi override");
        require(YumiSpaceIcons.get(0, 11).equals("📚"), "icon persists");
        require(!YumiSpaceLabels.isVisible(0, 22) && YumiSpaceLabels.isVisible(1, 22), "visibility per owner");
        require(YumiSpaceLabels.get(1, 11, "B original").equals("B check"), "same id does not share aliases");
        require(Arrays.equals(YumiSpaceOrder.orderedIndices(0, folders), new int[] {0, 3, 1, 2}), "A order survives restart");
        require(YumiSpaceOrder.orderedCustomIds(1, folders).equals(List.of(22, 33, 11)), "B order is independent");
        UserConfig.setOwner(0, 303);
        require(!YumiSpaceLabels.hasOverride(0, 11) && YumiSpaceIcons.get(0, 11).isEmpty(), "re-used slot no aliases/icons");
        require(YumiSpaceOrder.orderedCustomIds(0, folders).equals(List.of(11, 22, 33)), "re-used slot no old order");
        require(YumiSpaceOrder.orderedCustomIds(1, folders).equals(List.of(22, 33, 11)), "another owner unchanged");
        UserConfig.setOwner(0, 101);
        YumiSpaceLabels.set(0, 11, "");
        require(YumiSpaceLabels.get(0, 11, "Server rename").equals("Server rename"), "blank removes only local alias");
        System.out.println("Yumi Spaces: " + checked + " selection, owner, restart, RTL alias and ordering checks passed");
    }
}
