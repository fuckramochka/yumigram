#!/usr/bin/env python3
"""Replay the exact peer-color branch against retained display-list state.

This is a host state model, not a device RenderNode test. A child/header's
invalidation alone must not be assumed to re-record the list's decorations.
"""
from pathlib import Path
import os
import subprocess
import tempfile
root = Path(__file__).resolve().parents[2]
src = (root / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
bind = (root / "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ThemeBind.java").read_text()
start = src.index("        if (topView != null)", src.index("private void updatedPeerColor()"))
end = src.index("\n        if (onlineTextView", start)
branch = src[start:end]
assert "wasColorful != topView.hasColorById" in branch
assert "listView.invalidate();" in branch
assert "oldEdge != topView.color1 || oldCenter != topView.color2" in branch
assert "updateDrawable(view.getForeground());" in bind and "view.invalidate();" in bind
assert "if (wasPeerColor != peerColor) {\n                updatedPeerColor();" in src
harness = '''
public final class BackdropRefresh {
    static final class Peer {
        final int edge, center;
        Peer(int edge, int center){this.edge=edge;this.center=center;}
    }
    static final class ListNode {
        int redraws;
        void invalidate(){redraws++;}
    }
    static final class Top {
        boolean hasColorById;
        int color1, color2, redraws;
        void setBackgroundColorId(Peer peer, boolean animated){
            hasColorById=peer!=null;
            if (peer!=null){color1=peer.edge;color2=peer.center;}
            redraws++;
        }
    }
    Top topView=new Top();
    ListNode listView=new ListNode();
    boolean v2;
    Peer peerColor;
    boolean isProfileV2User(){return v2;}
    void apply(){BRANCH}
    static void check(boolean pass){if(!pass)throw new AssertionError();}
    public static void main(String[] args){
        Peer[] choices={null,new Peer(2,3),new Peer(2,4),new Peer(4,3),new Peer(2,3)};
        int checks=0;
        for(boolean v2:new boolean[]{false,true})
          for(boolean attached:new boolean[]{false,true})
            for(Peer old:choices) for(Peer now:choices) {
                BackdropRefresh a=new BackdropRefresh();
                a.v2=v2;
                a.topView.setBackgroundColorId(old,false);
                if(!attached)a.listView=null;
                a.peerColor=now;
                a.apply();
                boolean changed=(old==null)!=(now==null) ||
                    (old!=null && now!=null && (old.edge!=now.edge || old.center!=now.center));
                if(attached)check(a.listView.redraws==(v2&&changed?1:0));
                check(a.topView.redraws==2);
                a.apply(); // identical palette must never force another redraw
                if(attached)check(a.listView.redraws==(v2&&changed?1:0));
                checks++;
            }
        System.out.println(checks+" retained display-list palette transition cases passed");
    }
}
'''.replace("BRANCH",branch)
with tempfile.TemporaryDirectory() as temp:
    path=Path(temp)/"BackdropRefresh.java"
    path.write_text(harness)
    javac=os.environ.get("JAVAC","javac")
    subprocess.run([javac,"-d",temp,str(path)],check=True)
    subprocess.run(["java","-cp",temp,"BackdropRefresh"],check=True)
