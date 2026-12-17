package org.telegram.ui.music;

public final class SeekBarInputTest {
    private static void require(boolean ok, String scenario) {
        if (!ok) throw new AssertionError(scenario);
    }

    public static void main(String[] args) {
        SeekBarInput input = new SeekBarInput();
        TrackSeekGesture<Object> gesture = new TrackSeekGesture<>();
        Object a = new Object(), b = new Object();
        int owner = 19, second = 6;

        input.begin(owner);
        gesture.begin(a, a);
        require(!input.isOwner(second) && input.isOwner(owner), "second finger never owns the seek");
        int[] reorderedPointers = {second, owner};
        require(input.isOwner(reorderedPointers[1]) && !input.isOwner(reorderedPointers[0]), "index order not ownership");
        if (input.isOwner(owner)) {
            input.cancel();
            gesture.cancel();
        }
        require(!input.isOwner(second) && gesture.finish(a, a) == null, "owner lifts first; no transfer or finish");

        input.begin(owner); // Android can recycle a pointer ID in a new sequence.
        gesture.begin(a, a);
        require(input.isOwner(owner) && gesture.finish(b, b) == null, "recycled view cannot seek replacement track");
        input.cancel();
        require(input.pointer() == SeekBarInput.NO_POINTER, "system cancel clears ownership");

        input.begin(second);
        gesture.begin(b, b);
        require(input.isOwner(second) && gesture.finish(b, b) == b, "fresh gesture commits to B");

        require(Float.isNaN(SeekBarInput.target(Float.NaN)), "missing/NaN accessibility progress is rejected");
        require(Float.isNaN(SeekBarInput.target(Float.POSITIVE_INFINITY)), "infinite accessibility progress is rejected");
        require(SeekBarInput.target(1.2f) == 1f && SeekBarInput.target(-.2f) == 0f, "finite range clamps");
        require(SeekBarInput.step(.5f, true) > .5f && SeekBarInput.step(.5f, false) < .5f, "TalkBack steps both ways");
        require(SeekBarInput.step(0f, false) == 0f && SeekBarInput.step(1f, true) == 1f, "no action past endpoints");
        System.out.println("SeekBarInput: 11 pointer/route/accessibility assertions passed");
    }
}
