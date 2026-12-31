#!/usr/bin/env python3
"""Run the production self-profile link dispatch with offline navigation doubles."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile


REPO = Path(__file__).resolve().parents[2]
APP_JAVA = REPO / "TMessagesProj/src/main/java/org/telegram/ui"
START = '        if ("my-profile".equalsIgnoreCase(first)) {'
END = '        if ("notifications".equalsIgnoreCase(first)) {'

JAVA_PROBE = """
import java.util.ArrayDeque;
import java.util.HashMap;

public final class ProfileDeepLinkProbe {
    static final class Bundle extends HashMap<String, Object> {
        void putLong(String key, long number) { put(key, number); }
        void putBoolean(String key, boolean value) { put(key, value); }
    }
    static final class UserInfoActivity {}
    static final class ProfileTabMemory { static final String EXPLICIT_SCROLL = "explicit_scroll"; }
    static final class YumiConfig {
        static boolean enabled;
        static boolean isProfileV2Enabled() { return enabled; }
    }
    static final class UserConfig {
        long owner = 31;
        long getClientUserId() { return owner; }
    }
    static final class AndroidUtilities {
        static final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        static void runOnUIThread(Runnable task, long delay) {
            tasks.add(task);
        }
        static void runQueued() {
            require(tasks.size() == 1, "exactly one media scroll should be scheduled");
            tasks.remove().run();
        }
    }
    static final class SharedMediaLayout {
        static final int TAB_GIFTS = @GIFTS@, TAB_STORIES = @POSTS@;
        int target = -1;
        void scrollToPage(int tab) { target = tab; }
    }
    static final class ProfileActivity {
        final Bundle args;
        final ArrayDeque<Runnable> visible = new ArrayDeque<>();
        SharedMediaLayout sharedMediaLayout = new SharedMediaLayout();
        int scrolls;
        ProfileActivity(Bundle args) { this.args = args; }
        void whenFullyVisible(Runnable task) { visible.add(task); }
        void scrollToSharedMedia() { scrolls++; }
    }
    final UserConfig user = new UserConfig();
    Object screen;
    UserConfig getUserConfig() { return user; }
    void presentFragment(Object f) { screen = f; }
    boolean dispatch(String first, String second) {
@DISPATCH@
        return false;
    }
    static void require(boolean yes, String why) {
        if (!yes) throw new AssertionError(why);
    }
    ProfileActivity open(String route, long owner, boolean explicit, boolean gifts) {
        user.owner = owner;
        require(dispatch("my-profile", route), "unhandled profile route: " + route);
        final ProfileActivity p = (ProfileActivity) screen;
        require(Long.valueOf(owner).equals(p.args.get("user_id")), "wrong account for " + route);
        require(Boolean.TRUE.equals(p.args.get("my_profile")), "not marked as own profile");
        require(p.args.containsKey(ProfileTabMemory.EXPLICIT_SCROLL) == explicit, "wrong profile memory behavior");
        require(p.args.containsKey("open_gifts") == gifts, "wrong gifts argument");
        require(p.scrolls == 0 && p.sharedMediaLayout.target == -1, "scrolled before visibility");
        require(AndroidUtilities.tasks.isEmpty(), "scheduled before visibility");
        return p;
    }
    void checkScroll(String route, long owner, boolean explicit, boolean gifts, int expected) {
        ProfileActivity p = open(route, owner, explicit, gifts);
        require(p.visible.size() == 1, "visibility callback: " + route);
        user.owner = owner + 1;
        p.visible.remove().run();
        require(p.scrolls == 0, "not posted after visibility");
        AndroidUtilities.runQueued();
        require(p.sharedMediaLayout.target == expected, route + " targeted tab " + p.sharedMediaLayout.target
                + ", expected " + expected);
        require(p.scrolls == 1 && Long.valueOf(owner).equals(p.args.get("user_id")), "scroll/account ownership");
    }
    public static void main(String[] unused) {
        ProfileDeepLinkProbe probe = new ProfileDeepLinkProbe();
        ProfileActivity plain = probe.open(null, 31, false, false);
        require(plain.visible.isEmpty(), "plain own profile must keep its ordinary remembered tab route");
        probe.checkScroll("gifts", 31, false, true, SharedMediaLayout.TAB_GIFTS);
        probe.checkScroll("PoStS", 54, true, false, SharedMediaLayout.TAB_STORIES);
        ProfileActivity noMedia = probe.open("posts", 42, true, false);
        noMedia.sharedMediaLayout = null;
        noMedia.visible.remove().run();
        AndroidUtilities.runQueued();
        require(noMedia.scrolls == 0, "missing media layout must be harmless");
        require(probe.dispatch("my-profile", "edit") && probe.screen instanceof UserInfoActivity,
                "ordinary edit route changed");
        YumiConfig.enabled = true;
        for (String route : new String[]{"gifts","posts"}) {
            ProfileActivity owned = probe.open(route, 66, "posts".equals(route), "gifts".equals(route));
            require(owned.visible.isEmpty(), "V2 must not schedule a second delayed media scroll");
            probe.user.owner = 99;
            require(AndroidUtilities.tasks.isEmpty() && owned.scrolls == 0,
                    "V2 cannot retain delayed callback across account change");
        }
        require(probe.open(null, 71, false, false).visible.isEmpty(), "V2 plain profile unchanged");
        System.out.println("PASS: plain, gifts, posts, edit, separate owners, deferred visibility, missing media, and V2 single startup owner");
    }
}
"""


def tab_number(source, name):
    return re.search(rf"public static final int {name} = (\d+);", source).group(1)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path, default=APP_JAVA / "LinkManager.java")
    args = parser.parse_args()
    java = args.source.read_text()
    start = java.index(START)
    dispatch = java[start:java.index(END, start)].replace("org.telegram.messenger.yumigram.YumiConfig.", "YumiConfig.")
    media = (APP_JAVA / "Components/SharedMediaLayout.java").read_text()
    assert re.search(r"main_tab (?:instanceof TLRPC\.TL_profileTabPosts|== TLGen_ProfileTab\.profileTabPosts)[^\n]+\n\s*this\.initialTab = TAB_STORIES;",
                     media), "expected own profile Posts UI mapping"
    probe = (JAVA_PROBE.replace("@DISPATCH@", dispatch)
             .replace("@GIFTS@", tab_number(media, "TAB_GIFTS")).replace("@POSTS@", tab_number(media, "TAB_STORIES")))
    with tempfile.TemporaryDirectory(prefix="yumi-profile-deep-link-") as work:
        file = Path(work) / "ProfileDeepLinkProbe.java"
        file.write_text(probe)
        subprocess.run([os.environ.get("JAVAC", "javac"), "-d", work, str(file)], check=True)
        subprocess.run([os.environ.get("JAVA", "java"), "-cp", work, "ProfileDeepLinkProbe"], check=True)


if __name__ == "__main__":
    main()
