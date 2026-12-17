#!/usr/bin/env python3
"""Verify queue gesture integration and exercise the real Java snapshot guard."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
music = Path("TMessagesProj/src/main/java/org/telegram/ui/music")
queue_path = music / "MusicQueueView.java"
view = (root / queue_path).read_text() if len(sys.argv) == 1 else subprocess.check_output(
    ["git", "show", f"{sys.argv[1]}:{queue_path}"], cwd=root, text=True
)
for method, next_method in (("onMove(", "onChildDraw("), ("clearView(", "onSwiped("), ("onSwiped(", "attachToRecyclerView")):
    start = "@Override public " + ("boolean " if method == "onMove(" else "void ") + method
    tail = view.split(start, 1)[1].split(next_method, 1)[0]
    assert "gesture.matches(media.getPlayingMessageObject(), media.musicQueue())" in tail, f"{method} must check the live queue, not just the active song"
assert "new QueueGestureSnapshot<>(items, current, items.get(i))" in view
assert "QueueGestureSnapshot.sameTrack(a.currentAccount" in view
assert "oldItems.get(o) == nextItems.get(n)" in view, "fresh wrappers must be rebound"

guard = (root / music / "QueueGestureSnapshot.java").read_text().split("package org.telegram.ui.music;", 1)[1]
harness = """
class QueueGestureCheck {
    static void expect(boolean b, String invariant){if(!b)throw new AssertionError(invariant);}
    record Track(int account, long dialog, int message) {}
    public static void main(String[] args){
        var active = new Track(1, 123, 10);
        var selected = new Track(1, 123, 11);
        var third = new Track(1, 123, 12);
        var appended = new Track(1, 123, 13);
        var visible = new java.util.ArrayList<>(List.of(active,selected,third));
        var source = new QueueGestureSnapshot<>(visible,active,selected);
        visible.remove(selected);
        visible.add(selected);
        expect(source.matches(active,List.of(active,selected,third)),"optimistic move must not mutate its comparison snapshot");
        expect(!source.matches(active,List.of(active,selected,third,appended)),"external playlist append must not be overwritten");
        expect(!source.matches(active,List.of(active,third,selected)),"external reordering must not be overwritten");
        expect(!source.matches(active,List.of(active,selected,appended)),"same-size replacement must not be overwritten");
        expect(!source.matches(third,List.of(active,selected,third)),"track switch invalidates the gesture");
        expect(source.targets(selected)&&!source.targets(third),"shifted swipe cannot delete a different row");
        var rebuild = new Track(1,123,11);
        expect(!source.targets(rebuild)&&!source.matches(active,List.of(active,rebuild,third)),"rebuilt wrappers are not the original gesture");
        expect(QueueGestureSnapshot.sameTrack(1,123,11,1,123,11),"same-account stable IDs match for diff");
        expect(!QueueGestureSnapshot.sameTrack(1,123,11,2,123,11),"same peer/message in different accounts must not match");
        System.out.println("Queue gesture snapshot: unchanged queue, append, reorder, replacement, stale swipe and accounts passed");
    }
}
"""
with tempfile.TemporaryDirectory() as temp:
    file = Path(temp) / "QueueGestureCheck.java"
    # Java source launch runs the first top-level class; keep the guard second.
    imports, guard = guard.split("/**", 1)
    file.write_text(imports+harness+"\n/**"+guard)
    subprocess.run(["java", str(file)], check=True)
