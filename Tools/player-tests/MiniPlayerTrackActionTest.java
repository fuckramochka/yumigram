package org.telegram.ui;

public final class MiniPlayerTrackActionTest {
    private record Song(int account, int message) {}

    public static void main(String[] args) {
        var mini = new MiniPlayerTrackAction<Song>();
        var a = new Song(0, 11);
        var b = new Song(0, 12);
        check(!mini.canAct(null), "nothing is actionable before an item is displayed");

        check(mini.bind(a) && mini.canAct(a), "play button and accessibility seek target the displayed track");
        check(mini.startDrag(a) && mini.canPreview(a), "starts normal scrub on A");
        check(mini.finishDrag(a) == a && mini.finishDrag(a) == null, "normal release accepts exactly one seek");

        mini.startDrag(a);
        check(!mini.canPreview(b) && mini.finishDrag(b) == null, "old A gesture cannot reach new B without UI rebind");
        check(!mini.canAct(b), "stale play/button action must not control unseen B");

        mini.startDrag(a);
        check(mini.bind(b) && mini.finishDrag(b) == null, "rebinding the mini-player cancels the drag");
        check(mini.canAct(b) && mini.boundTrack() == b, "new B accepts deliberate new actions");

        mini.bind(a);
        mini.startDrag(a);
        mini.bind(b);
        mini.bind(a);
        check(mini.finishDrag(a) == null, "A→B→A during one gesture does not resurrect canceled input");

        mini.startDrag(a);
        mini.cancelDrag();
        check(mini.finishDrag(a) == null, "Android ACTION_CANCEL or detach must not seek");
        check(!mini.startDrag(new Song(0,11)), "equal metadata is not the same active track instance");
        check(mini.bind(null) && !mini.canAct(a), "playback reset clears actions");
        System.out.println("MiniPlayerTrackActionTest: 12 checks passed");
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
