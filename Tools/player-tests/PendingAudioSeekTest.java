package org.telegram.messenger;

public final class PendingAudioSeekTest {
    public static void main(String[] args) {
        var seek = new PendingAudioSeek();
        require(!seek.hasRequest() && seek.takePosition(4000) == -1, "initial state has no pending position");
        require(seek.set(.75f) && seek.hasRequest(), "restore request is queued");
        require(seek.set(0) && seek.hasRequest(), "explicit start replaces restore; zero is not unset");
        require(seek.takePosition(-9223372036854775807L) == -1 && seek.hasRequest(), "unknown duration retains request");
        require(seek.takePosition(0) == -1 && seek.hasRequest(), "empty decoder retains request");
        require(seek.takePosition(4000) == 0 && !seek.hasRequest(), "ready decoder receives exact zero");
        require(seek.takePosition(4000) == -1, "request is applied only once");
        require(seek.set(1.1f) && seek.takePosition(4000) == 4000, "progress clamps to end");
        require(seek.set(-.3f) && seek.takePosition(4000) == 0, "progress clamps to start");
        require(seek.set(.75f) && !seek.set(Float.NaN) && seek.takePosition(4_000_000_000L) == 3_000_000_000L,
                "invalid input does not destroy valid pending seek and long positions do not overflow");
        seek.set(.6f);
        seek.clear();
        require(!seek.hasRequest() && seek.takePosition(4000) == -1, "track changes discard pending seeks");
        require(seek.set(0), "seek to start with a saved near-tail position");
        require(!seek.shouldFinish(false, true, .9999f), "BUFFERING before READY must not skip pending zero");
        require(seek.takePosition(0) == -1 && !seek.shouldFinish(false, true, .9999f),
                "IDLE with unknown duration also must not skip ahead");
        require(seek.shouldFinish(true, false, .9999f), "a genuine decoder ENDED still completes the track");
        long readyPosition = seek.takePosition(10_000);
        require(readyPosition == 0 && !seek.shouldFinish(false, true, readyPosition / 10_000f),
                "READY applies zero before the seek's follow-up BUFFERING");
        require(seek.shouldFinish(false, true, .9999f), "non-seeking players keep the normal tail fallback");
        System.out.println("PendingAudioSeekTest: 17 checks passed");
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
