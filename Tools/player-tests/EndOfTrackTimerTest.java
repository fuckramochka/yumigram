package org.telegram.messenger.yumigram.player;

public final class EndOfTrackTimerTest {
    public static void main(String[] args) {
        var timer = new EndOfTrackTimer();
        var a = track(0, 100, 41, 11, 0, 5);
        var b = track(0, 100, 41, 12, 0, 6);
        require(!timer.arm(null), "unsupported source cannot arm");
        require(!timer.arm(track(0, 100, 41, 11, 0, 0)), "no local decoder cannot arm");
        require(!timer.arm(track(0, 0, 41, 11, 0, 5)), "logged-out slot cannot arm");
        require(timer.arm(a), "local playback arms the timer");
        require(timer.matches(a), "same paused/resumed decoder retains the timer");
        require(!timer.complete(b), "manually selected B cannot consume A's timer");
        require(!timer.complete(track(1, 100, 41, 11, 0, 5)), "same message in another account is not A");
        require(!timer.complete(track(0, 101, 41, 11, 0, 5)), "reused account slot cannot consume the timer");
        require(!timer.complete(track(0, 100, 42, 11, 0, 5)), "same message ID in a different dialog is not A");
        require(!timer.complete(track(0, 100, 41, 11, 903, 5)), "an event copy is not A");
        require(!timer.complete(track(0, 100, 41, 11, 0, 7)), "reopened A has a different decoder");
        require(!timer.complete(null), "external or detached callback cannot pause playback");
        require(timer.complete(a), "natural end for A consumes the timer once");
        require(!timer.complete(a), "duplicate decoder end cannot pause again");
        require(timer.arm(a) && timer.clear(), "explicit track teardown cancels targeting");
        require(!timer.matches(b) && !timer.complete(a), "quick A→B→A changes cannot resurrect old alarms");
        require(timer.arm(a) && !timer.arm(null) && timer.complete(a), "failed arm leaves a valid pending target alone");
        require(!timer.completeLiveSource(() -> { throw new AssertionError("idle timer touched Cast"); }),
                "normal autoplay with no pending end timer does not consult optional Cast");
        require(timer.arm(a) && !timer.completeLiveSource(() -> {
            throw new IllegalStateException("Cast initialization failed");
        }) && !timer.isArmed(), "optional runtime failure cannot pause or block queue continuation");
        require(timer.arm(a) && !timer.completeLiveSource(() -> {
            throw new NoClassDefFoundError("optional Cast library missing");
        }) && !timer.isArmed(), "missing optional linkage cannot stop the potential remote stream");
        require(EndOfTrackTimer.readLocalSource(() -> {
            throw new IllegalStateException("Cast status unavailable");
        }) == null, "unknown source cannot arm or replace an existing minute timer");
        require(timer.arm(a) && timer.completeLiveSource(() -> a) && !timer.isArmed(),
                "healthy local decoder still honors end-of-track");
        System.out.println("EndOfTrackTimerTest: 22 checks passed");
    }

    private static EndOfTrackTimer.Track track(int account, long owner, long dialog, int message, long event, long decoder) {
        return new EndOfTrackTimer.Track(account, owner, dialog, message, event, decoder);
    }

    private static void require(boolean passed, String reason) {
        if (!passed) throw new AssertionError(reason);
    }
}
