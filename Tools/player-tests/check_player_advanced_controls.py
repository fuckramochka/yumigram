#!/usr/bin/env python3
"""Source-bound checks for the minimal player chrome and owner-scoped lyrics timing UI.

Exercises production callbacks through isolated host views. Android rendering and
real playback are deliberately out of scope.
"""
from pathlib import Path
import os
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
MUSIC = ROOT / "TMessagesProj/src/main/java/org/telegram/ui/music"
source = (MUSIC / "YumiMusicPlayer.java").read_text(encoding="utf-8")

def method(name):
    start = re.search(r"^    (?:private|@Override protected) [^\n]*\b" + name + r"\(", source, re.M).start()
    body = source.index("{", start)
    depth = 1
    end = body + 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]

# No hidden main-view hit targets or stale update references.
assert "qualityChip" not in source and "eqChip" not in source
chip_build = source[source.index("LinearLayout chips = row(c);"):source.index("// Optically Balanced")]
assert re.findall(r"chips\.addView\((\w+)\)", chip_build) == ["speedChip", "sleepChip"]
assert 'speedChip = infoChip(c, "1.0×", this::openSpeedSheet);' in chip_build
assert "speedChip.setText" in method("updateInfoChips")
assert "updateSleepChip()" in method("updateInfoChips")
assert source.count("audioBadge(song)") == 1 and "audioBadge(song)" in method("openEqualizerSheet")
menu = method("menu")
assert menu.count("this::openEqualizerSheet") == 1
assert "VectorIcon.EQUALIZER" in menu
assert "if (canAdjustLyricsTiming(timingTarget))" in menu
assert "final MessageObject timingTarget = song;" in menu
assert "lyricsTimingLabel(), false, () -> openLyricsTimingSheet(timingTarget)" in menu
assert "audioTab = dockTab(c, VectorIcon.AUDIO_OUTPUT" in source
assert "this::devices" in menu
for name in ["mode", "bind", "onStop"]:
    assert "closeLyricsTimingSheet();" in method(name), name
assert "setMinHeight(dp(48))" in method("timingAction")
assert "RIPPLE_MASK_ROUNDRECT_6DP" in method("timingAction")
assert "glassPill" not in method("timingAction")
assert "ACCESSIBILITY_LIVE_REGION_POLITE" in method("openLyricsTimingSheet")

# All new strings use the selected app locale, not the old player tr() fallback.
keys = {"YumiLyricsTiming", "YumiLyricsTimingLater", "YumiLyricsTimingEarlier", "YumiLyricsTimingReset"}
assert set(re.findall(r"YumiLocale\.getString\(R\.string\.(YumiLyricsTiming\w*)\)", source)) == keys
for locale in ("", "-uk", "-ru", "-de"):
    tree = ET.parse(ROOT / f"TMessagesProj/src/main/res/values{locale}/strings.xml")
    for key in keys:
        entries = tree.findall(f"./string[@name='{key}']")
        assert len(entries) == 1 and entries[0].text, (locale, key)

METHODS = ["canAdjustLyricsTiming", "changeLyricsTiming", "lyricsTimingLabel",
           "closeLyricsTimingSheet", "timingAction", "openLyricsTimingSheet"]

fixture = """
package org.telegram.ui.music;
import java.util.*;
import java.util.function.Consumer;
public final class PlayerTimingReplay {
    static final class MessageObject { final int currentAccount; MessageObject(int account) { currentAccount = account; } }
    static final class UserConfig { static int selectedAccount = 2; }
    static final class Library { int account = 2; }
    static final class Media { MessageObject playing; MessageObject getPlayingMessageObject() { return playing; } }
    static final class SyncedLyricsView {
        MessageObject song;
        boolean timed = true;
        long offset;
        int writes;
        boolean hasTimedLyricsFor(MessageObject target) { return timed && song == target; }
        long getLyricsOffsetMs() { return offset; }
        void shiftLyricsOffset(long delta) { offset = Math.max(-10000, Math.min(10000, offset + delta)); writes++; }
        void resetLyricsOffset() { offset = 0; writes++; }
    }
    static final class Context {}
    static final class Typeface { static final Object DEFAULT_BOLD = new Object(); }
    static final class Gravity { static final int START = 1, CENTER_VERTICAL = 2, CENTER = 3; }
    static final class ColorUtils { static int setAlphaComponent(int c, int a) { return c; } }
    static final class Theme { static final int RIPPLE_MASK_ROUNDRECT_6DP = 7; static Object createSelectorDrawable(int c,int mask) { return new Object(); } }
    static class View {
        static final int ACCESSIBILITY_LIVE_REGION_POLITE = 1;
        Runnable click;
        void performClick() { if (click != null) click.run(); }
    }
    static final class TextView extends View {
        String text; int height;
        TextView(String text) { this.text = text; }
        void setGravity(int g) {} void setTypeface(Object t) {}
        void setPadding(int a,int b,int c,int d) {}
        void setMinHeight(int h) { height = h; }
        void setBackground(Object d) {}
        void setAccessibilityLiveRegion(int r) {}
        void setText(String value) { text = value; }
    }
    static final class LinearLayout extends View {
        static final int VERTICAL = 1;
        List<View> children = new ArrayList<>();
        LinearLayout(Context c) {}
        void setOrientation(int v) {}
        void setPadding(int a,int b,int c,int d) {}
        void addView(View v,int w,int h) { children.add(v); }
    }
    static final class R { static final class string { static final int YumiLyricsTiming=1, YumiLyricsTimingLater=2, YumiLyricsTimingEarlier=3, YumiLyricsTimingReset=4; } }
    static final class YumiLocale { static String getString(int id) { return Integer.toString(id); } }
    static final class YumiGlassSheet {
        boolean showing;
        LinearLayout content;
        Consumer<YumiGlassSheet> listener;
        YumiGlassSheet(Context c,boolean d,boolean a,int accent,String title,String subtitle) {}
        void setOnDismissListener(Consumer<YumiGlassSheet> l) { listener = l; }
        boolean isShowing() { return showing; }
        void dismiss() { if (!showing) return; showing = false; if (listener != null) listener.accept(this); }
        void show() { showing = true; }
        YumiGlassSheet setCustomContent(View v) { content = (LinearLayout) v; return this; }
        void click(int index) { content.children.get(index).performClick(); }
        String readout() { return ((TextView)content.children.get(0)).text; }
    }
    final int selectedAccountAtOpen=2, ink=0, currentAccent=0;
    final boolean dark=true, animate=true;
    final Library library = new Library();
    final Media media = new Media();
    SyncedLyricsView lyrics = new SyncedLyricsView();
    YumiGlassSheet lyricsTimingSheet;
    MessageObject song = new MessageObject(2);
    boolean showing = true;
    int mode=1;
    boolean isShowing() { return showing; }
    Context getContext() { return new Context(); }
    int dp(int n) { return n; }
    TextView label(Context c,String t,float sz,int color) { return new TextView(t); }
    TextView tabularLabel(Context c,String t,float sz,int color) { return label(c,t,sz,color); }
    void action(View v,Runnable r) { v.click=r; }
    void bindFixture() { media.playing=song; lyrics.song=song; }
    %METHODS%
    static int cases;
    static void require(boolean value,String reason) {
        ++cases;
        if (!value) throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        var player = new PlayerTimingReplay();
        player.bindFixture();
        var a = player.song;
        player.openLyricsTimingSheet(a);
        var sheet = player.lyricsTimingSheet;
        require(sheet != null && sheet.isShowing(), "valid timed current song opens");
        require(sheet.content.children.size()==4, "readout + 3 full actions");
        require(sheet.readout().equals("+0.0s"), "zero readout");
        for (int i=1;i<4;i++) require(((TextView)sheet.content.children.get(i)).height >=48, "min touch height");
        sheet.click(1);
        require(player.lyrics.offset==-500 && sheet.readout().equals("-0.5s"), "later adjusts -500");
        sheet.click(2); sheet.click(2);
        require(player.lyrics.offset==500 && sheet.readout().equals("+0.5s"), "repeated earlier, live readout");
        sheet.click(3);
        require(player.lyrics.offset==0 && sheet.readout().equals("+0.0s"), "reset current song");
        require(player.lyrics.writes==4 && player.lyricsTimingSheet==sheet && sheet.showing, "one write per valid action; keep sheet visible");

        player.closeLyricsTimingSheet();
        require(player.lyricsTimingSheet==null && !sheet.showing, "cleanup dismisses and clears");
        player.openLyricsTimingSheet(a);
        var fresh = player.lyricsTimingSheet;
        sheet.click(2);
        require(player.lyrics.writes==4 && fresh.showing && player.lyricsTimingSheet==fresh, "stale same-song UI cannot mutate or close new owner");
        fresh.click(2);
        require(player.lyrics.writes==5 && player.lyrics.offset==500, "new owner still works");

        // Same account, distinct track object. Old callback must not touch the new track.
        player.song = new MessageObject(2); player.bindFixture(); player.lyrics.offset = -1000;
        fresh.click(3);
        require(player.lyrics.writes==5 && player.lyrics.offset==-1000 && player.lyricsTimingSheet==null, "stale track denied");
        player.openLyricsTimingSheet(a);
        require(player.lyricsTimingSheet==null, "stale overflow target cannot open sheet");

        // Exhaustive combinations of independently invalid owner and UI/track scopes.
        for (int mask=0;mask<256;mask++) {
            UserConfig.selectedAccount=2;
            var f = new PlayerTimingReplay(); f.bindFixture();
            f.openLyricsTimingSheet(f.song);
            var owner=f.lyricsTimingSheet;
            var selected=f.song;
            if ((mask&1)!=0) f.showing=false;
            if ((mask&2)!=0) f.mode=2;
            if ((mask&4)!=0) UserConfig.selectedAccount=3;
            if ((mask&8)!=0) f.media.playing=new MessageObject(2);
            if ((mask&16)!=0) f.library.account=3;
            if ((mask&32)!=0) f.lyrics.timed=false;
            if ((mask&64)!=0) f.lyrics.song=new MessageObject(2);
            if ((mask&128)!=0) f.closeLyricsTimingSheet();
            boolean allowed=mask==0;
            require(f.changeLyricsTiming(owner, selected, 500, false)==allowed, "owner/status mask "+mask);
            require(f.lyrics.writes==(allowed?1:0), "write mask "+mask);
        }
        UserConfig.selectedAccount=2;
        var f = new PlayerTimingReplay(); f.bindFixture();
        f.lyrics.timed=false; f.openLyricsTimingSheet(f.song);
        require(f.lyricsTimingSheet==null, "unsynced lyrics do not expose timing");
        f.lyrics=null; f.openLyricsTimingSheet(f.song);
        require(f.lyricsTimingSheet==null, "missing lyrics do not expose timing");
        f.openLyricsTimingSheet(null);
        require(f.lyricsTimingSheet==null, "null current cannot open");
        java.lang.System.out.println("PASS: "+cases+" actual source-extracted player timing entry/owner/row callback assertions (host views)");
    }
}
""".replace("%METHODS%", "\n".join(method(name) for name in METHODS))

with tempfile.TemporaryDirectory(prefix="yumi-player-timing-") as tmp:
    temp = Path(tmp)
    java_file = temp / "PlayerTimingReplay.java"
    java_file.write_text(fixture, encoding="utf-8")
    subprocess.run([os.environ.get("JAVAC", "javac"), "--release", "17", "-d", str(temp),
                    str(java_file), str(MUSIC / "TrackSeekGesture.java")], check=True)
    subprocess.run([os.environ.get("JAVA", "java"), "-cp", str(temp), "org.telegram.ui.music.PlayerTimingReplay"], check=True)
print("PASS: minimal main chrome, existing EQ/speed/audio routes, overflow handoff, lifecycle, and 16 localized action strings")
