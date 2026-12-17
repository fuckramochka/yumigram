package org.telegram.ui.music;

public final class PlayerPositionClockTest {
    public static void main(String[] args) {
        var clock = new PlayerPositionClock();
        clock.reset(100);
        require(3000, clock.frame(100, true, 1f, () -> 3000), "first frame anchors to decoder");
        require(3500, clock.frame(600, true, 1f, PlayerPositionClockTest::unexpected), "no polling on steady frames");
        require(3490, clock.frame(600, false, 1f, () -> 3490), "buffering transition anchors to decoder");
        require(3490, clock.frame(8000, false, 1f, PlayerPositionClockTest::unexpected), "long buffering keeps clock still");
        require(3500, clock.frame(8100, true, 1f, () -> 3500), "resumed playback does not count buffering time");
        require(3700, clock.frame(8300, true, 1f, PlayerPositionClockTest::unexpected), "resumed clock advances");
        require(3720, clock.frame(8320, true, 2f, () -> 3720), "speed change does not reinterpret old elapsed time");
        require(4120, clock.frame(8520, true, 2f, PlayerPositionClockTest::unexpected), "new rate applies going forward");
        require(3720, clock.anchor(-1, 8600), "unavailable decoder does not reset position to zero");
        require(3720, clock.frame(8600, false, 2f, () -> -1), "paused unavailable decoding falls back to last observation");
        clock.reset(9000);
        require(0, clock.frame(9000, false, 1f, PlayerPositionClockTest::unexpected), "track replacement discards old anchor");
        System.out.println("PlayerPositionClockTest: 11 checks passed");
    }
    private static long unexpected() { throw new AssertionError("unexpected decoder poll"); }
    private static void require(long expected, long actual, String reason) {
        if (expected != actual) throw new AssertionError(reason + ": " + actual + " != " + expected);
    }
}
