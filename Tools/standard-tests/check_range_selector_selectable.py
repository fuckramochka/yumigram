#!/usr/bin/env python3
"""Exact native range selector and both picker delegate/adapter routes, synthetic rows.
No media, files, Android process, or actual selection/send."""
from pathlib import Path
import subprocess,tempfile,sys
root=Path(sys.argv[1]).resolve()
native=Path(sys.argv[2]).resolve()
source=root if root.is_file() else root/"TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerViewItemRangeSelector.java"
s=source.read_text()
if len(sys.argv)>3:
    assert s.replace("if (itemPosition >= 0 && itemPosition < delegate.getItemCount() && delegate.isIndexSelectable(itemPosition)) {","if (itemPosition != RecyclerView.NO_POSITION) {",1)==Path(sys.argv[3]).read_text()

def method(src,sig,start=0):
    a=src.index(sig,start);b=src.index("{",a)+1;d=1
    while d:
        d+=(src[b]=="{")-(src[b]=="}");b+=1
    return src[a:b]

photo=(native/"TMessagesProj/src/main/java/org/telegram/ui/PhotoPickerActivity.java").read_text()
attach=(native/"TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertPhotoLayout.java").read_text()
rv=(native/"TMessagesProj/src/main/java/androidx/recyclerview/widget/RecyclerView.java").read_text()
a=photo.index("private class ListAdapter extends RecyclerListView.SelectionAdapter")
photo_adapter="\n".join(method(photo,x,a) for x in ["public int getItemCount()","public int getItemViewType(int position)"])
a=attach.index("private MediaController.PhotoEntry getPhoto(int position)")
attach_adapter="\n".join(method(attach,x,a) for x in ["public int getItemCount()","public int getItemViewType(int position)","private MediaController.PhotoEntry getPhoto(int position)"])
def delegate(source):
    a=source.index("new RecyclerViewItemRangeSelector(new RecyclerViewItemRangeSelector.RecyclerViewItemRangeSelectorDelegate()")
    return "\n".join(method(source,x,a) for x in ["public int getItemCount()","public boolean isSelected(int index)","public boolean isIndexSelectable(int index)","public void setSelected(View view, int index, boolean selected)"]).replace("public boolean isSelected(int index) {","public boolean isSelected(int index) {\n selectedReads++;",1)
dispatch=method(rv,"private boolean dispatchToOnItemTouchListeners(MotionEvent e)")
find=method(rv,"private boolean findInterceptingOnItemTouchListener(MotionEvent e)")
# O11 helper introduced for the native document-picker list mode; old native O10 expression's equivalent also works.
if "private boolean isListSortActive()" in photo:
    photo_list_helpers="\n".join(method(photo,x) for x in ["private boolean canUseListSort()","private boolean isListSortActive()"])
else:
    photo_list_helpers="private boolean isListSortActive(){return listSort&&isDocumentsPicker;}"
java=r"""
import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.RecyclerViewItemRangeSelector;
import java.util.*;
class RangeSelectableFixture {
    static int checks, scenarios;
    static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static class MediaController{
        static class PhotoEntry{int imageId;PhotoEntry(int i){imageId=i;}}
        static class SearchImage{String id;SearchImage(String i){id=i;}}
        static class AlbumEntry{ArrayList<PhotoEntry> photos=new ArrayList<>();}
    }
    static class TextUtils{static boolean isEmpty(String s){return s==null||s.isEmpty();}}
    static class PhotoAttachPhotoCell extends View{
        int calls;
        Runnable action;
        void callDelegate(){calls++;if(action!=null)action.run();}
    }
    abstract static class Owner implements RecyclerViewItemRangeSelector.RecyclerViewItemRangeSelectorDelegate{
        int starts,stops,selectedReads; boolean shouldSelect=true;
        public void onStartStopSelection(boolean b){if(b)starts++;else stops++;}
        abstract void setActualSelection(PhotoAttachPhotoCell cell);
        abstract void clearRows();
    }
    static class PhotoOwner extends Owner{
        MediaController.AlbumEntry selectedAlbum;
        boolean listSort,isDocumentsPicker,imageSearchEndReached;
        String lastSearchString="synthetic";
        List<MediaController.SearchImage> searchResult=new ArrayList<>();
        List<String> recentSearches=new ArrayList<>();
        HashMap<Object,Object> selectedPhotos=new HashMap<>();
        final class ListAdapter{
PHOTO_ADAPTER
        }
        final ListAdapter listAdapter=new ListAdapter();
PHOTO_HELPERS
PHOTO_DELEGATE
        void setActualSelection(PhotoAttachPhotoCell cell){
            cell.action=()->{Object id=selectedAlbum!=null?selectedAlbum.photos.get(cell.position).imageId:searchResult.get(cell.position).id;
                if(shouldSelect)selectedPhotos.put(id,new Object());else selectedPhotos.remove(id);};
        }
        void clearRows(){if(selectedAlbum!=null)selectedAlbum.photos.clear();searchResult.clear();recentSearches.clear();}
    }
    static class AttachOwner extends Owner {
        boolean mediaEnabled=true,hasCamera,noGalleryPermissions,needCamera=true,showAvatarConstructor,hasCameraSpaceRow,noCameraPermissions;
        int itemsPerRow=3,photosStartRow,photosEndRow,itemsCount;
        final static int VIEW_TYPE_EMPTY=7,VIEW_TYPE_CAMERA_PERMISSION_BUTTON=8,VIEW_TYPE_AVATAR_CONSTRUCTOR=4,VIEW_TYPE_CELL_PERMISSION=3;
        MediaController.AlbumEntry selectedAlbumEntry=new MediaController.AlbumEntry(),galleryAlbumEntry=selectedAlbumEntry;
        ArrayList<MediaController.PhotoEntry> cameraPhotos=new ArrayList<>();
        HashMap<Object,Object> selectedPhotos=new HashMap<>();
        class Adapter{
ATTACH_ADAPTER
        }
        final Adapter adapter=new Adapter();
ATTACH_ENTRY
ATTACH_DELEGATE
        void setActualSelection(PhotoAttachPhotoCell cell){
            cell.action=()->{var entry=adapter.getPhoto(cell.position);ok(entry!=null,"valid attach photo");
                if(shouldSelect)selectedPhotos.put(entry.imageId,new Object());else selectedPhotos.remove(entry.imageId);};
        }
        void clearRows(){selectedAlbumEntry.photos.clear();cameraPhotos.clear();}
    }
    static class Subject {
        Owner owner; RecyclerView rv=new RecyclerView(); RecyclerViewItemRangeSelector selector;
        PhotoAttachPhotoCell startCell;
        Subject(Owner owner,int start){
            this.owner=owner;
            selector=new RecyclerViewItemRangeSelector(owner);
            rv.addOnItemTouchListener(selector);
            rv.adapter=new RecyclerView.Adapter(owner.getItemCount());
            startCell=photo(start);rv.child=startCell;
            ok(selector.setIsActive(startCell,true,start,owner.shouldSelect),"activation selects actual photo");
            ok(rv.dispatch(new MotionEvent(MotionEvent.ACTION_MOVE,0,100)),"vendor claims active range");
        }
        PhotoAttachPhotoCell photo(int index){var p=new PhotoAttachPhotoCell();p.position=index;owner.setActualSelection(p);return p;}
        void move(View v,int y){rv.child=v;rv.dispatch(new MotionEvent(MotionEvent.ACTION_MOVE,0,y));}
        void skip(int position,int y,boolean stalePhoto){
            View v=stalePhoto?photo(position):new View();v.position=position;
            int reads=owner.selectedReads;
            move(v,y);ok(owner.selectedReads==reads,"invalid row must skip isSelected index "+position);
            if(v instanceof PhotoAttachPhotoCell)ok(((PhotoAttachPhotoCell)v).calls==0,"stale photo not selected");
        }
        void finish(){rv.dispatch(new MotionEvent(MotionEvent.ACTION_UP,0,100));ok(owner.stops==1,"native end once");ok(AndroidUtilities.pending()==0,"autoscroll removed");}
    }
    static void web(boolean selected,int size,int y){
        scenarios++;AndroidUtilities.reset();
        var p=new PhotoOwner();p.shouldSelect=selected;
        for(int i=0;i<size;i++){p.searchResult.add(new MediaController.SearchImage("q"+i));if(!selected)p.selectedPhotos.put("q"+i,new Object());}
        var s=new Subject(p,0);ok(s.startCell.calls==1,"native initial photo");
        var next=s.photo(1);s.move(next,y);ok(next.calls==1&&p.selectedPhotos.containsKey("q1")==selected,"native valid move");
        int reads=p.selectedReads;s.move(next,y);ok(p.selectedReads==reads,"repeat same valid photo suppressed");
        ok(p.listAdapter.getItemViewType(size)==1,"native visible web loading row");
        s.skip(size,y,false); // exact original crash
        s.skip(size+1,y,true);s.skip(-1,y,true);s.skip(-2,y,true);
        s.move(next,y);ok(p.selectedReads==reads,"invalid row cannot replace last valid index");
        var last=s.photo(size-1);s.move(last,y);ok(last.calls==1&&p.selectedPhotos.containsKey("q"+(size-1))==selected,"valid after invalid rows");
        if(y==0||y==199){ok(AndroidUtilities.pending()==1,"native edge queue untouched");AndroidUtilities.runOne();ok(s.rv.scrollCalls==1&&AndroidUtilities.pending()==1,"native edge reschedules");}
        p.clearRows();s.rv.adapter=new RecyclerView.Adapter(p.getItemCount());
        s.skip(size-1,100,true);s.finish();
    }
    static void local(boolean selected,int y) {
        scenarios++;AndroidUtilities.reset();
        var p=new PhotoOwner();p.shouldSelect=selected;p.selectedAlbum=new MediaController.AlbumEntry();
        for(int i=0;i<4;i++){p.selectedAlbum.photos.add(new MediaController.PhotoEntry(i));if(!selected)p.selectedPhotos.put(i,new Object());}
        var s=new Subject(p,0);
        var v=s.photo(1);s.move(v,y);ok(v.calls==1&&p.selectedPhotos.containsKey(1)==selected,"native album photo");
        s.skip(4,y,true);s.skip(-2,y,true);
        var v2=s.photo(2);s.move(v2,y);ok(v2.calls==1,"album valid reentry");
        p.clearRows();s.rv.adapter=new RecyclerView.Adapter(0);s.skip(2,100,true);s.finish();
    }
    static void attach(boolean selected,int y){
        scenarios++;AndroidUtilities.reset();
        var p=new AttachOwner();p.shouldSelect=selected;
        for(int i=0;i<6;i++){p.selectedAlbumEntry.photos.add(new MediaController.PhotoEntry(i));if(!selected)p.selectedPhotos.put(i,new Object());}
        var s=new Subject(p,1);
        ok(p.adapter.getItemViewType(0)==1,"native camera row");
        ok(p.adapter.getItemViewType(3)==5,"native camera space");
        var next=s.photo(2);s.move(next,y);ok(next.calls==1&&p.selectedPhotos.containsKey(1)==selected,"attach valid");
        s.skip(0,y,false);s.skip(3,y,false);
        int end=p.getItemCount()-1;ok(p.adapter.getItemViewType(end)==2,"native trailing spacer");
        s.skip(end,y,false);s.skip(end+1,y,true);
        var another=s.photo(4);s.move(another,y);ok(another.calls==1&&p.selectedPhotos.containsKey(2)==selected,"attach valid after special rows");
        p.clearRows();s.rv.adapter=new RecyclerView.Adapter(p.getItemCount());s.skip(4,100,true);s.finish();
    }
    public static void main(String[]args){
        web(true,3,100); // baseline actual web footer get(size) throws
        for(boolean select:new boolean[]{true,false})for(int y:new int[]{0,100,199}){
            for(int n:new int[]{3,4,12})web(select,n,y);
            local(select,y);attach(select,y);
        }
        System.out.println("PASS "+scenarios+" scenarios, "+checks+" exact selector MOVE/native picker delegate assertions");
    }
}
"""
java=java.replace("PHOTO_ADAPTER",photo_adapter).replace("PHOTO_HELPERS",photo_list_helpers).replace("PHOTO_DELEGATE",delegate(photo)).replace("ATTACH_ADAPTER",attach_adapter).replace("ATTACH_ENTRY",method(attach,"private MediaController.PhotoEntry getPhotoEntryAtPosition(int position)")).replace("ATTACH_DELEGATE",delegate(attach))
stubs={
"android/view/MotionEvent.java":"""package android.view;public class MotionEvent {public static final int ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_DOWN=0; int action;float x,y;public MotionEvent(int a,float x,float y){action=a;this.x=x;this.y=y;}public int getAction(){return action;}public float getX(){return x;}public float getY(){return y;}}""",
"android/view/View.java":"""package android.view;public class View{public int position=0;}""",
"org/telegram/messenger/AndroidUtilities.java":"""package org.telegram.messenger;import java.util.*;public class AndroidUtilities{static final ArrayDeque<Runnable> queue=new ArrayDeque<>();public static int dp(int x){return x;}public static void runOnUIThread(Runnable r){queue.addLast(r);}public static void runOnUIThread(Runnable r,long delay){runOnUIThread(r);}public static void cancelRunOnUIThread(Runnable r){queue.removeIf(a->a==r);}public static int pending(){return queue.size();}public static void reset(){queue.clear();}public static void runOne(){if(!queue.isEmpty())queue.removeFirst().run();}}""",
"androidx/recyclerview/widget/RecyclerView.java":"""package androidx.recyclerview.widget;import android.view.*;import java.util.*;public class RecyclerView {
public static final int NO_POSITION=-1;public static class Adapter{int n;public Adapter(int n){this.n=n;}public int getItemCount(){return n;}}
public Adapter adapter;public View child;public int scrollCalls;
public Adapter getAdapter(){return adapter;}public int getMeasuredHeight(){return 200;}public View findChildViewUnder(float x,float y){return child;}public int getChildAdapterPosition(View v){return v.position;}public void scrollBy(int x,int y){scrollCalls++;}
public interface OnItemTouchListener{boolean onInterceptTouchEvent(RecyclerView rv,MotionEvent e);void onTouchEvent(RecyclerView rv,MotionEvent e);void onRequestDisallowInterceptTouchEvent(boolean d);}
final ArrayList<OnItemTouchListener> mOnItemTouchListeners=new ArrayList<>();OnItemTouchListener mInterceptingOnItemTouchListener;
public void addOnItemTouchListener(OnItemTouchListener l){mOnItemTouchListeners.add(l);}public boolean dispatch(MotionEvent e){return dispatchToOnItemTouchListeners(e);}
"""+dispatch+find+"}",
"org/telegram/ui/Components/RecyclerViewItemRangeSelector.java":s,
"RangeSelectableFixture.java":java,
}
with tempfile.TemporaryDirectory() as t:
    d=Path(t)
    for k,v in stubs.items():
        f=d/k;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(v)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",t,*[str(d/k) for k in stubs]],check=True)
    subprocess.run(["java","-cp",t,"RangeSelectableFixture"],check=True)
