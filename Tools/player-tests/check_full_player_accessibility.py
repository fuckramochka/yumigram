#!/usr/bin/env python3
"""Exercise the actual full-player click listeners and touch-release branches on the host."""
import argparse
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[2]
ACTIVITY = ROOT / "TMessagesProj/src/main/java/org/telegram/ui/Components/AudioPlayerAlert.java"


def transport_source(source, direction, index):
    button = f"{direction}Button"
    start = source.index(f"buttons[{index}] = {button} = new RLottieImageView(context)")
    end = source.index(f"buttons[{index + 1}] =", start)
    block = source[start:end]
    release = re.search(r"case MotionEvent.ACTION_UP:[\s\S]*?^ {24}(if \([^\n]+\) \{\n[\s\S]*?^ {24}\})",
                        block, re.MULTILINE)
    if release is None:
        raise ValueError(f"{button} touch release not found")
    listener = re.search(rf"^ {{8}}{button}\.setOnClickListener\(v -> \{{\n[\s\S]*?^ {{8}}\}}\);",
                         block, re.MULTILINE)
    return (listener.group() if listener else "", release.group(1))


JAVA = """
class TransportReplay {
    interface Listener { void click(Transport view); }
    static class Transport {
        private Listener listener;
        float progress = .5f;
        int animations;
        void setOnClickListener(Listener value) { listener = value; }
        boolean performClick() {
            if (listener == null) return false;
            listener.click(this);
            return true;
        }
        void setProgress(float value) { progress = value; }
        void playAnimation() { ++animations; }
    }

    record MotionEvent(int action) {
        static final int ACTION_UP = 1, ACTION_CANCEL = 3;
        int getAction() { return action; }
    }
    static class System {
        static long now = 1000;
        static long currentTimeMillis() { return now; }
    }
    static class MediaController {
        static final MediaController INSTANCE = new MediaController();
        int previous, next;
        static MediaController getInstance() { return INSTANCE; }
        void playPreviousMessage() { ++previous; }
        void playNextMessage() { ++next; }
    }

    final Transport prevButton = new Transport(), nextButton = new Transport();

    void bind() {
        %PREV_CLICK%
        %NEXT_CLICK%
    }
    void releasePrevious(MotionEvent event, int rewindingState, int elapsed, boolean touchStillPressed) {
        long startTime = System.now;
        System.now += elapsed;
        new Object() {
            boolean isPressed() { return touchStillPressed; }
            boolean performClick() { return prevButton.performClick(); }
            void dispatch() { %PREV_RELEASE% }
        }.dispatch();
    }
    void releaseNext(MotionEvent event, boolean pressed, boolean touchStillPressed) {
        new Object() {
            boolean isPressed() { return touchStillPressed; }
            boolean performClick() { return nextButton.performClick(); }
            void dispatch() {
                %NEXT_RELEASE%
            }
        }.dispatch();
    }
    boolean performClick() { return prevButton.performClick(); }

    static void expect(boolean value, String reason) {
        if (!value) throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        var fixture = new TransportReplay();
        fixture.bind();
        var media = MediaController.getInstance();
        var up = new MotionEvent(MotionEvent.ACTION_UP);
        var cancel = new MotionEvent(MotionEvent.ACTION_CANCEL);

        fixture.releasePrevious(up, 0, 120, true);
        fixture.releaseNext(up, false, true);
        expect(media.previous == 1 && media.next == 1, "short touch must change exactly one track");
        expect(fixture.prevButton.animations == 1 && fixture.nextButton.animations == 1,
                "short touch animates each control once");

        expect(fixture.prevButton.performClick(), "Previous has no callable click action");
        expect(fixture.nextButton.performClick(), "Next has no callable click action");
        expect(media.previous == 2 && media.next == 2, "direct click must use the same track commands as touch");
        expect(fixture.prevButton.animations == 2 && fixture.nextButton.animations == 2 &&
                fixture.prevButton.progress == 0 && fixture.nextButton.progress == 0,
                "direct click resets and plays the existing animation");

        fixture.releasePrevious(up, -1, 450, true);
        fixture.releasePrevious(up, 0, 300, true);
        fixture.releasePrevious(cancel, 0, 100, true);
        fixture.releasePrevious(up, 0, 100, false);
        fixture.releaseNext(up, true, true);
        fixture.releaseNext(up, false, false);
        fixture.releaseNext(cancel, false, true);
        expect(media.previous == 2 && media.next == 2, "hold, drag off either transport, or cancel must not change tracks");
        java.lang.System.out.println("PASS: full-player direct click, short touch, animation and held/canceled release");
    }
}
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--activity", type=Path, default=ACTIVITY)
    source = parser.parse_args().activity.read_text(encoding="utf-8")
    prev_click, prev_release = transport_source(source, "prev", 1)
    next_click, next_release = transport_source(source, "next", 3)
    fixture = (JAVA.replace("%PREV_CLICK%", prev_click).replace("%NEXT_CLICK%", next_click)
               .replace("%PREV_RELEASE%", prev_release).replace("%NEXT_RELEASE%", next_release))
    with TemporaryDirectory(prefix="yumi-full-player-transport-") as folder:
        java_file = Path(folder) / "TransportReplay.java"
        java_file.write_text(fixture, encoding="utf-8")
        subprocess.run([os.environ.get("JAVAC", "javac"), "--release", "17", "-d", folder, str(java_file)], check=True)
        subprocess.run([os.environ.get("JAVA", "java"), "-cp", folder, "TransportReplay"], check=True)


if __name__ == "__main__":
    main()
