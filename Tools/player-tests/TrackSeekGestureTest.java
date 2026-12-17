package org.telegram.ui.music;

/** Standalone JVM regression; does not need Gradle, Android XML, or an emulator. */
public final class TrackSeekGestureTest {
    private record Track(int account, long dialog, int message) {}

    public static void main(String[] args) {
        Track songA = new Track(0, 42L, 123);
        Track songB = new Track(0, 42L, 124);
        Track otherAccount = new Track(1, 42L, 123);
        Track restartedSongA = new Track(0, 42L, 123);
        TrackSeekGesture<Track> scrub = new TrackSeekGesture<>();

        scrub.begin(songA, songA);
        require(scrub.preview(songA, songA) == songA, "drag starts on the original track");
        require(scrub.finish(songA, songA) == songA, "normal release commits exactly one seek");
        require(scrub.finish(songA, songA) == null, "duplicate release cannot seek again");

        scrub.begin(songA, songA);
        require(scrub.finish(songB, songB) == null, "auto-next during drag must not seek song B");

        scrub.begin(songA, songA);
        require(scrub.preview(songA, otherAccount) == null, "account switch before UI rebind stops preview");
        require(scrub.finish(songA, otherAccount) == null, "account switch cannot commit a stale seek");

        scrub.begin(songA, songA);
        scrub.cancel();
        require(scrub.finish(songA, songA) == null, "cancelled or detached scrub must not seek");

        require(songA.equals(restartedSongA), "comparison must distinguish equal tracks in tests");
        scrub.begin(songA, songA);
        require(scrub.finish(restartedSongA, restartedSongA) == null, "a restarted decoder cannot receive the old gesture");

        scrub.begin(songA, songB);
        require(scrub.finish(songA, songA) == null, "gesture starting during track replacement is not armed");
        require(!TrackSeekGesture.isCurrent(songA, songB, songB), "repeat-hold callback stops after auto-next");
        require(!TrackSeekGesture.isCurrent(null, null, null), "no player never permits a repeat callback");

        System.out.println("TrackSeekGestureTest: 11 checks passed");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
