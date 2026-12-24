#!/usr/bin/env python3
"""Actual row probe method in a host touch model; Android fixture covers real child hit."""
from pathlib import Path
import os
import subprocess
import tempfile
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
src=(ui/"Cells/TextDetailCell.java").read_text()
recycler=(ui/"Components/RecyclerListView.java").read_text()
assert "if (currentChildView.onTouchEvent(childEvent))" in recycler
assert "if (currentChildView != null && !interceptedByChild)" in recycler
start=src.index("    public boolean onTouchEvent(MotionEvent ev)")
end=src.index("\n    @Override",start)
method=src[start:end].strip()
assert "profileV2Username && rightValueTextView.getVisibility() == VISIBLE" in method
harness='''
public class HitProbe {
    static final int VISIBLE=0;
    static final class MotionEvent {
        final float x,y;
        MotionEvent(float x,float y){this.x=x;this.y=y;}
        float getX(){return x;} float getY(){return y;}
    }
    static class Row {
        public boolean onTouchEvent(MotionEvent e){return false;}
    }
    static class LinkView {
        final int left,top;
        boolean linked,visible=true;
        LinkView(int left,int top){this.left=left;this.top=top;}
        int getLeft(){return left;} int getTop(){return top;}
        int getVisibility(){return visible?VISIBLE:8;}
        Object hit(int x,int y){return linked&&x>=3&&x<13&&y>=2&&y<9?this:null;}
    }
    static class Cell extends Row {
        boolean profileV2Username;
        LinkView valueTextView=new LinkView(16,11);
        LinkView textView=new LinkView(16,35);
        LinkView rightValueTextView=new LinkView(16,66);
        METHOD
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        int cases=0;
        for(boolean extra:new boolean[]{false,true})
          for(boolean active:new boolean[]{false,true})
            for(boolean visible:new boolean[]{false,true})
              for(boolean rtl:new boolean[]{false,true}) {
                Cell c=new Cell();
                c.profileV2Username=extra;
                c.rightValueTextView=new LinkView(rtl?140:16,66);
                c.rightValueTextView.linked=active;
                c.rightValueTextView.visible=visible;
                c.valueTextView.linked=true; c.textView.linked=true;
                check(c.onTouchEvent(new MotionEvent(20,15)));
                check(c.onTouchEvent(new MotionEvent(20,39)));
                check(c.onTouchEvent(new MotionEvent(c.rightValueTextView.left+4,70))==(extra&&active&&visible));
                check(!c.onTouchEvent(new MotionEvent(c.rightValueTextView.left+16,70)));
                check(!c.onTouchEvent(new MotionEvent(c.rightValueTextView.left+4,90)));
                cases+=5;
              }
        System.out.println(cases+" primary row/extra link probe checks passed");
    }
}
'''.replace("METHOD",method)
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"HitProbe.java";path.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,str(path)],check=True)
    subprocess.run(["java","-cp",tmp,"HitProbe"],check=True)
