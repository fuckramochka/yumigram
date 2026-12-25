#!/usr/bin/env python3
"""Exercise actual story Cell checkbox visuals and adapter attachment with fake animations.

No Android process, media, actual views, gallery or user selection is accessed.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/GalleryListView.java").read_text()


def method(sig):
    a = source.index(sig)
    b = source.index("{", a) + 1
    d = 1
    while d:
        d += (source[b] == "{") - (source[b] == "}")
        b += 1
    return source[a:b]


checkbox = method("public void setCheckbox(boolean visible, int checked, boolean animated)")
attached = method("public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder)")
multiple = method("public boolean isMultiple()")
assert "cell.setCheckbox(isMultiple(), selectedPhotos.indexOf(photo), cell.currentObject == photo);" in source
assert source.count("cell.setCheckbox(false, -1, false);") >= 2

fixture = r"""
import java.util.*;
class StoryCheckboxFixture {
    static final int VISIBLE=0,GONE=8,VIEW_TYPE_ENTRY=2;
    static class CubicBezierInterpolator {
        static final Object EASE_OUT_QUINT=new Object();
    }
    @interface NonNull {}
    static int assertions;
    static void require(boolean condition,String detail){
        assertions++;if(!condition)throw new AssertionError(detail);
    }
    static class Container {
        int visibility=VISIBLE;
        void setVisibility(int v){visibility=v;}
    }
    static class CheckBox {
        float alpha=1,scaleX=1,scaleY=1;
        boolean checked,animated;
        int num=-1,calls;
        final Animator animator=new Animator(this);
        Animator animate(){return animator;}
        void setAlpha(float value){ alpha=value; }
        void setScaleX(float value){scaleX=value;}
        void setScaleY(float value){scaleY=value;}
        void setChecked(boolean value,boolean animate){checked=value;animated=animate;calls++;}
        void setNum(int n){num=n;}
    }
    static class Transition {
        final CheckBox box;
        final float alpha,x,y;
        final Runnable end;
        final Object interpolation;
        final long duration;
        boolean cancelled;
        Transition(CheckBox box,float a,float x,float y,Runnable end,Object interpolation,long duration){
            this.box=box;alpha=a;this.x=x;this.y=y;this.end=end;this.interpolation=interpolation;this.duration=duration;
        }
        void finish(){
            if(!cancelled){box.alpha=alpha;box.scaleX=x;box.scaleY=y;}
            // Deliberately adversarial: deliver a stale end callback even after cancellation.
            if(end!=null)end.run();
        }
    }
    static class Animator {
        final CheckBox box;
        Transition current;
        float a,x,y;
        Runnable end;
        Object interpolation;
        long duration;
        boolean callbackOnCancel;
        int cancels;
        Animator(CheckBox box){this.box=box;}
        Animator alpha(float v){a=v;return this;}
        Animator scaleX(float v){x=v;return this;}
        Animator scaleY(float v){y=v;return this;}
        Animator withEndAction(Runnable action){end=action;return this;}
        Animator setInterpolator(Object v){interpolation=v;return this;}
        Animator setDuration(long v){duration=v;return this;}
        void start(){
            if(current!=null)current.cancelled=true;
            current=new Transition(box,a,x,y,end,interpolation,duration);
        }
        void cancel(){
            cancels++;
            if(current!=null){
                current.cancelled=true;
                if(callbackOnCancel&&current.end!=null)current.end.run();
                current=null;
            }
        }
    }
    static class MediaController { static class PhotoEntry {} }
    static class Cell {
        final boolean alwaysShowCheckbox;
        final CheckBox checkBox=new CheckBox();
        final Container checkBoxContainer=new Container();
        Object currentObject;
        long checkboxVisibilityGeneration;
        Cell(boolean forced){alwaysShowCheckbox=forced;}
CHECKBOX
    }
    static class RecyclerView {
        static class ViewHolder {
            final Object itemView;
            final int type;
            ViewHolder(Object v,int t){itemView=v;type=t;}
            int getItemViewType(){return type;}
        }
    }
    static class AdapterBase {
        int attachments;
        public void onViewAttachedToWindow(RecyclerView.ViewHolder h){attachments++;}
    }
    static class Adapter extends AdapterBase {
        boolean multipleOnClick;
        final ArrayList<MediaController.PhotoEntry> selectedPhotos=new ArrayList<>();
ATTACHED
MULTIPLE
    }
    static void shown(Cell cell,String detail){
        require(cell.checkBoxContainer.visibility==VISIBLE,detail+" container visible");
        require(cell.checkBox.alpha==1f&&cell.checkBox.scaleX==1f&&cell.checkBox.scaleY==1f,detail+" alpha/scale fully shown");
    }
    static void hidden(Cell cell,String detail){
        require(cell.checkBoxContainer.visibility==GONE,detail+" container hidden");
        require(cell.checkBox.alpha==0f&&cell.checkBox.scaleX==.7f&&cell.checkBox.scaleY==.7f,detail+" alpha/scale hidden");
    }
    static Transition animate(Cell cell,boolean visible,int checked){
        cell.setCheckbox(visible,checked,true);
        Transition t=cell.checkBox.animator.current;
        require(t!=null&&t.duration==320&&t.interpolation==CubicBezierInterpolator.EASE_OUT_QUINT,"original animation curve/duration");
        require(t.alpha==(visible||cell.alwaysShowCheckbox?1f:0f),"original visibility animation target");
        require(cell.checkBoxContainer.visibility==VISIBLE,"animated container is present");
        return t;
    }
    static void checked(Cell cell,int index,boolean animated,String detail){
        require(cell.checkBox.checked==(index>=0),detail+" checked state");
        require(cell.checkBox.animated==animated,detail+" original checkbox animation flag");
        if(index>=0)require(cell.checkBox.num==index,detail+" selection number");
    }
    public static void main(String[] args){
        Cell cell=new Cell(false);
        Transition hide=animate(cell,false,-1);hide.finish();hidden(cell,"completed hide");
        cell.setCheckbox(true,2,false);shown(cell,"rebind after completed hide");checked(cell,2,false,"rebind");
        // Delayed stale hide-end must never hide a new row or a later shown checkbox.
        hide=animate(cell,false,-1);
        cell.setCheckbox(true,0,false);shown(cell,"rebind during hide");
        hide.finish();shown(cell,"stale cancelled hide after rebind");checked(cell,0,false,"stale callback does not change check");
        hide=animate(cell,false,-1);
        Transition show=animate(cell,true,1);
        hide.finish();require(cell.checkBoxContainer.visibility==VISIBLE,"older hide cannot hide animated show in flight");
        show.finish();shown(cell,"latest animated show");checked(cell,1,true,"animated checked state");
        hide.finish();shown(cell,"stale hide after latest animation");
        show=animate(cell,true,2);
        cell.setCheckbox(false,-1,false);hidden(cell,"nonanimated hide cancels show");
        show.finish();hidden(cell,"stale completed show cannot alter final visual state");
        // Invalidate generation before cancelling even if the underlying animator invokes its old end synchronously.
        cell.checkBox.animator.callbackOnCancel=true;
        hide=animate(cell,false,-1);
        cell.setCheckbox(true,3,false);shown(cell,"synchronous cancelled end followed by reset");checked(cell,3,false,"reset after synchronous cancellation");
        // Actual adapter attach calls the nonanimated method with current selected object and order.
        Adapter adapter=new Adapter();
        MediaController.PhotoEntry p0=new MediaController.PhotoEntry();
        MediaController.PhotoEntry p1=new MediaController.PhotoEntry();
        adapter.selectedPhotos.add(p0);adapter.selectedPhotos.add(p1);
        cell.currentObject=p1;
        hide=animate(cell,false,-1);hide.finish();
        adapter.onViewAttachedToWindow(new RecyclerView.ViewHolder(cell,VIEW_TYPE_ENTRY));
        shown(cell,"actual attach rebind");checked(cell,1,false,"actual attach selected number");
        require(adapter.selectedPhotos.equals(List.of(p0,p1)),"attach preserves selection and order");
        cell.currentObject=new Object();adapter.onViewAttachedToWindow(new RecyclerView.ViewHolder(cell,VIEW_TYPE_ENTRY));
        hidden(cell,"actual attach non-photo draft");checked(cell,-1,false,"draft checkbox unselected");
        require(adapter.attachments==2,"native super attach retained");
        // Collaging/always-show checkbox stays shown for both requested values.
        Cell forced=new Cell(true);
        for(boolean requested:new boolean[]{false,true})for(int checked:new int[]{-1,0,4}){
            forced.setCheckbox(requested,checked,false);shown(forced,"always show");checked(forced,checked,false,"always show numbering");
            var t=animate(forced,requested,checked);t.finish();shown(forced,"always show animated");checked(forced,checked,true,"always show animated numbering");
        }
        // Deterministic stress: all visibility/animation state pairs across rebinds.
        int transitions=0;
        for(boolean always:new boolean[]{false,true})
          for(boolean firstVisible:new boolean[]{false,true})
            for(boolean firstAnimated:new boolean[]{false,true})
              for(boolean secondVisible:new boolean[]{false,true})
                for(boolean secondAnimated:new boolean[]{false,true})
                  for(int firstCheck:new int[]{-1,0,3})
                    for(int secondCheck:new int[]{-1,0,2}){
                        Cell c=new Cell(always);c.setCheckbox(firstVisible,firstCheck,firstAnimated);
                        Transition old=c.checkBox.animator.current;
                        c.setCheckbox(secondVisible,secondCheck,secondAnimated);
                        Transition latest=c.checkBox.animator.current;
                        if(old!=null)old.finish();
                        if(latest!=null)latest.finish();
                        if(always||secondVisible)shown(c,"matrix final shown");
                        else hidden(c,"matrix final hidden");
                        checked(c,secondCheck,secondAnimated,"matrix state");
                        require(c.checkBox.calls==2,"exactly one checked update per bind");
                        transitions++;
                    }
        System.out.println("Story checkbox lifecycle: "+transitions+" transitions, "+assertions+" assertions passed");
    }
"""
fixture = fixture.replace("CHECKBOX", checkbox).replace("ATTACHED", attached).replace("MULTIPLE", multiple)
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "StoryCheckboxFixture.java")
    java.write_text(fixture + "\n}\n")
    subprocess.run(["java", str(java)], check=True)
