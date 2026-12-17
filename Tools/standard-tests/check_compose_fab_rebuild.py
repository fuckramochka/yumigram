#!/usr/bin/env python3
"""Run the retained-dialogs compose FAB ownership regression on JDK 17+."""
import os
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui"


def between(src, start, end, offset=0):
    first = src.index(start, offset)
    return src[first:src.index(end, first)]


host = (UI / "MainTabsActivity.java").read_text()
dialogs = (UI / "DialogsActivity.java").read_text()
owner = between(host, "        if (composition != null", "        updateLayoutWrapper =",
                host.rindex("\n", 0, host.index("            createPixelComposeButton(context);") - 1))
owner = owner.replace("org.telegram.messenger.yumigram.style.InterfaceStyle", "InterfaceStyle")
creator = between(host, "    private void createPixelComposeButton", "    private void updatePixelComposeButton")
# View construction is stubbed; carry over any direct child mutation in this method.
creator_writes = "\n".join(re.findall(r"[^\n]*dialogsActivity\.setPixelComposeButtonSuppressed\([^\n]*", creator))
child = between(dialogs, "    private void updateFloatingButtonVisibility", "    public boolean performNewMessageAction")
java = """
public class ComposeFabRebuild {
    enum InterfaceStyle { MD3_PIXEL, STANDARD, YUMI, LIQUID_GLASS }
    record Composition(InterfaceStyle style) {}
    static class Button {
        boolean visible = true;
        void setButtonVisible(boolean visible, boolean animated) { this.visible = visible; }
    }
    static class Controller {
        boolean composeActionAvailable;
        void setComposeActionAvailable(boolean available) { composeActionAvailable = available; }
    }
    static class Dialogs {
        boolean onlySelect, inPreviewMode, searching, floatingButtonHidden;
        int initialDialogsType, folderId, communityId;
        final Controller mainTabsActivityController = new Controller();
        Button floatingButton3, floatingButtonStories;
""" + child + """
    }

    final Dialogs dialogsActivity = new Dialogs();
    Button pixelComposeButton;

    void createPixelComposeButton(Object context) {
        pixelComposeButton = new Button();
""" + creator_writes + """
    }

    void rebuild(InterfaceStyle style, boolean searching) {
        pixelComposeButton = null;
        dialogsActivity.floatingButton3 = new Button();
        dialogsActivity.floatingButtonStories = new Button();
        dialogsActivity.searching = searching;
        dialogsActivity.updateFloatingButtonVisibility(false);
        var composition = new Composition(style);
        Object context = new Object();
""" + owner + """
        boolean available = dialogsActivity.mainTabsActivityController.composeActionAvailable;
        // Model a settled, visible Chats tab; animation/rendering is not exercised.
        if (pixelComposeButton != null) pixelComposeButton.visible = available;
        boolean pixel = pixelComposeButton != null && pixelComposeButton.visible;
        boolean stock = dialogsActivity.floatingButton3.visible;
        if (available != !searching || pixel != (!searching && style == InterfaceStyle.MD3_PIXEL)
                || stock != (!searching && style != InterfaceStyle.MD3_PIXEL)
                || dialogsActivity.floatingButtonStories.visible != stock) {
            throw new AssertionError(style + " searching=" + searching + ": stock=" + stock
                    + ", pixel=" + pixel + ", available=" + available);
        }
    }

    public static void main(String[] args) {
        var host = new ComposeFabRebuild();
        for (var style : InterfaceStyle.values()) {
            host.rebuild(InterfaceStyle.MD3_PIXEL, false);
            host.rebuild(style, false);
            host.rebuild(style, true);
            host.rebuild(InterfaceStyle.MD3_PIXEL, false);
        }
        System.out.println("PASS: retained dialogs across MD3 Pixel, Standard, Yumi and Liquid Glass");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    source = Path(tmp) / "ComposeFabRebuild.java"
    source.write_text(java)
    java_home = os.environ.get("JAVA_HOME")
    subprocess.run([str(Path(java_home) / "bin/java") if java_home else "java", str(source)], check=True)
