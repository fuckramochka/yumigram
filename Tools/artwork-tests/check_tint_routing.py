"""Run the production bind adapter and check the two public caller contracts."""
from pathlib import Path
import re
import subprocess
import tempfile

base = Path(__file__).resolve().parents[2] / "TMessagesProj/src/main/java/org/telegram/ui"
manager = (base / "music/ArtworkManager.java").read_text()
bind = manager.split("    public static void bind(", 1)[1].split("    static void bindPalette(", 1)[0]
mini = (base / "YumiMiniPlayerView.java").read_text()
context = (base / "Components/FragmentContextView.java").read_text()
assert re.search(r"ArtworkManager\.bind\(coverImage,\s*track,\s*true,\s*null\)", mini)
assert re.search(r"ArtworkManager\.bind\(musicCover,\s*messageObject,\s*true,\s*color\s*->", context)

harness = """
public class ArtworkTintRoutingCheck {
    interface Tint { void ready(int color); }
    interface PaletteCallback { void ready(Palette palette); }
    record Palette(int primary) {}
    static class BackupImageView {}
    static class MessageObject {}
    static final BackupImageView VIEW = new BackupImageView();
    static final MessageObject SONG = new MessageObject();
    static int binds, palettes, result;
    static void bindPalette(BackupImageView view, MessageObject song, boolean small, PaletteCallback consumer) {
        if (view != VIEW || song != SONG || !small) throw new AssertionError("thumbnail args");
        binds++;
        if (consumer != null) {
            palettes++;
            consumer.ready(new Palette(42));
        }
    }
    PRODUCTION
    public static void main(String[] args) {
        bind(VIEW, SONG, true, null);
        if (binds != 1 || palettes != 0) throw new AssertionError("display-only route must not opt into palettes");
        bind(VIEW, SONG, true, value -> result = value);
        if (binds != 2 || palettes != 1 || result != 42) throw new AssertionError("real tint callback is lost");
        System.out.println("Artwork tint routing: mini thumbnail skips palette, context consumer receives color");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    file = Path(tmp) / "ArtworkTintRoutingCheck.java"
    file.write_text(harness.replace("PRODUCTION", "public static void bind(" + bind))
    subprocess.run(["java", str(file)], check=True)
