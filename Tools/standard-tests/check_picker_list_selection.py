#!/usr/bin/env python3
"""Exercise actual picker list and grid selection refresh using synthetic rows only."""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/PhotoPickerActivity.java").read_text()


def method(sig):
    a = source.index(sig)
    b = source.index("{", a) + 1
    d = 1
    while d:
        d += (source[b] == "{") - (source[b] == "}")
        b += 1
    return source[a:b]


actual = "\n".join(method(sig) for sig in (
    "private void updateCheckedPhotoIndices()",
    "private int addToSelectedPhotos(Object object, int index)",
    "private void onListItemClick(View view, Object item)"
))
assert "documentCell.setChecked(selectedPhotos.containsKey(photoEntry.imageId), false);" in source
fixture = r"""
import java.util.*;
class PickerSelectionFixture {
    static class MediaController {
        static class PhotoEntry {
            final int imageId;
            int resetCalls;
            PhotoEntry(int id){imageId=id;}
            void reset(){resetCalls++;}
        }
        static class SearchImage {
            final String id;
            int resetCalls;
            SearchImage(String id){this.id=id;}
            void reset(){resetCalls++;}
        }
        static class AlbumEntry {
            final ArrayList<PhotoEntry> photos=new ArrayList<>();
        }
    }
    static class View {
        final Integer tag;
        View(int index){tag=index;}
        Object getTag(){return tag;}
    }
    static class SharedDocumentCell extends View {
        boolean checked, animated;
        int updates;
        SharedDocumentCell(int index){super(index);}
        void setChecked(boolean value,boolean animate){
            checked=value;animated=animate;updates++;
        }
    }
    static class PhotoAttachPhotoCell extends View {
        int num=-999, updates;
        PhotoAttachPhotoCell(int index){super(index);}
        void setNum(int n){num=n;updates++;}
    }
    static class ListView {
        ArrayList<View> children=new ArrayList<>();
        int getChildCount(){return children.size();}
        View getChildAt(int i){return children.get(i);}
    }
    boolean allowIndices=true;
    MediaController.AlbumEntry selectedAlbum;
    ArrayList<MediaController.SearchImage> searchResult=new ArrayList<>();
    ListView listView=new ListView();
    HashMap<Object,Object> selectedPhotos=new HashMap<>();
    ArrayList<Object> selectedPhotosOrder=new ArrayList<>();
    static class Provider {
        int calls,lastIndex=-1;
        void updatePhotoAtIndex(int index){calls++;lastIndex=index;}
    }
    Provider provider=new Provider();
    static class Delegate {
        int changes;
        void selectedPhotosChanged(){changes++;}
    }
    Delegate delegate=new Delegate();
    int lastButtonState;
    void updatePhotosButton(int state){lastButtonState=state;}

    static int assertions;
    static void require(boolean condition,String detail){
        assertions++;if(!condition)throw new AssertionError(detail);
    }
    void populate(int n,boolean grid){
        selectedAlbum=new MediaController.AlbumEntry();
        selectedPhotos.clear();selectedPhotosOrder.clear();listView.children.clear();
        for(int i=0;i<n;i++){
            selectedAlbum.photos.add(new MediaController.PhotoEntry(100+i));
            listView.children.add(grid?new PhotoAttachPhotoCell(i):new SharedDocumentCell(i));
        }
        listView.children.add(new View(-1)); // unaffected other row
    }
    void choose(int... indices){
        for(int i:indices)require(addToSelectedPhotos(selectedAlbum.photos.get(i),-1)==-1,"add returns old native sentinel");
    }
    void checkList(String detail){
        for(int i=0;i<selectedAlbum.photos.size();i++){
            var entry=selectedAlbum.photos.get(i);
            var cell=(SharedDocumentCell)listView.getChildAt(i);
            require(cell.checked==selectedPhotos.containsKey(entry.imageId),detail+" photo "+entry.imageId+" actual "+cell.checked);
        }
    }
    void checkGrid(String detail){
        for(int i=0;i<selectedAlbum.photos.size();i++){
            var entry=selectedAlbum.photos.get(i);
            var cell=(PhotoAttachPhotoCell)listView.getChildAt(i);
            require(cell.num==selectedPhotosOrder.indexOf(entry.imageId),detail+" photo index "+i);
        }
    }
    static void unchanged(PickerSelectionFixture p,Map<Object,Object> map,List<Object> order,String detail){
        require(p.selectedPhotos.equals(map),detail+" selected map preserved");
        require(p.selectedPhotosOrder.equals(order),detail+" selected send order preserved");
    }
    void checkedRefresh(String detail){
        Map<Object,Object> map=new HashMap<>(selectedPhotos);
        List<Object> order=new ArrayList<>(selectedPhotosOrder);
        updateCheckedPhotoIndices();
        checkList(detail);unchanged(this,map,order,detail);
        for(int i=0;i<selectedAlbum.photos.size();i++){
            var row=(SharedDocumentCell)listView.getChildAt(i);
            require(!row.animated,detail+" refresh stays nonanimated");
        }
    }
    public static void main(String[] args){
        var p=new PickerSelectionFixture();p.populate(5,false);
        p.choose(2,0,4);
        p.checkedRefresh("first selected index0, middle selected, absent");
        require(p.addToSelectedPhotos(p.selectedAlbum.photos.get(2),-1)==0,"remove first returns old index0");
        require(p.selectedPhotosOrder.equals(List.of(100,104)),"first removal reindexes original order");
        p.checkList("first removal all visible list checks");
        p.onListItemClick(p.listView.getChildAt(4),p.selectedAlbum.photos.get(4));
        require(p.selectedPhotosOrder.equals(List.of(100)),"list tap removes selected");
        require(p.lastButtonState==2&&p.delegate.changes==1,"ordinary remove callback unchanged");
        require(((SharedDocumentCell)p.listView.getChildAt(4)).animated,"clicked row animation unchanged");
        p.checkList("tap removal all remaining and absent checks");
        p.onListItemClick(p.listView.getChildAt(3),p.selectedAlbum.photos.get(3));
        require(p.selectedPhotosOrder.equals(List.of(100,103)),"list tap adds selected in original order");
        require(p.lastButtonState==1&&p.delegate.changes==2,"ordinary add callback unchanged");
        p.checkList("tap add row");
        p.checkedRefresh("explicit later refresh");
        // All 256 selection masks, with order reversed and each existing row removed.
        for(int mask=0;mask<256;mask++){
            p.populate(8,false);
            for(int i=7;i>=0;i--)if((mask&(1<<i))!=0)p.choose(i);
            p.checkedRefresh("mask "+mask);
            for(int i=7;i>=0;i--)if((mask&(1<<i))!=0){
                int oldIndex=p.selectedPhotosOrder.indexOf(100+i);
                require(p.addToSelectedPhotos(p.selectedAlbum.photos.get(i),i)==oldIndex,"remove old index");
                p.checkList("reindex mask "+mask+" remove "+i);
                require(p.selectedAlbum.photos.get(i).resetCalls==1&&p.provider.lastIndex==i,"native reset/provider unchanged");
            }
            require(p.selectedPhotos.isEmpty()&&p.selectedPhotosOrder.isEmpty(),"selection fully removed");
        }
        // A stale order is not a selection checkbox authority; normal bind uses the map.
        p.populate(4,false);p.choose(2);
        p.selectedPhotosOrder.add(101);
        p.checkedRefresh("map authority even if a stale key remains in order");
        // Existing no-indices guard remains unchanged.
        p.allowIndices=false;
        int before=((SharedDocumentCell)p.listView.getChildAt(0)).updates;
        p.updateCheckedPhotoIndices();
        require(((SharedDocumentCell)p.listView.getChildAt(0)).updates==before,"disabled indices untouched");
        // Album grid branch still uses positional order and updates on removal.
        p.allowIndices=true;p.populate(5,true);p.choose(3,1,4);
        p.updateCheckedPhotoIndices();p.checkGrid("album grid before");
        require(p.addToSelectedPhotos(p.selectedAlbum.photos.get(3),-1)==0,"grid remove first");
        p.checkGrid("album grid after");
        // Search grid branch keeps its original string keys and order semantics.
        p.selectedAlbum=null;p.selectedPhotos.clear();p.selectedPhotosOrder.clear();p.listView.children.clear();p.searchResult.clear();
        for(int i=0;i<4;i++){p.searchResult.add(new MediaController.SearchImage("id"+i));p.listView.children.add(new PhotoAttachPhotoCell(i));}
        p.addToSelectedPhotos(p.searchResult.get(1),-1);p.addToSelectedPhotos(p.searchResult.get(3),-1);
        p.updateCheckedPhotoIndices();
        require(((PhotoAttachPhotoCell)p.listView.getChildAt(0)).num==-1,"search absent");
        require(((PhotoAttachPhotoCell)p.listView.getChildAt(1)).num==0,"search first");
        require(((PhotoAttachPhotoCell)p.listView.getChildAt(3)).num==1,"search second");
        p.addToSelectedPhotos(p.searchResult.get(1),1);
        require(((PhotoAttachPhotoCell)p.listView.getChildAt(3)).num==0&&((PhotoAttachPhotoCell)p.listView.getChildAt(1)).num==-1,"search grid reindex unchanged");
        System.out.println("Picker checkmarks: 256 selection masks, "+assertions+" assertions passed (list refresh/removal and unchanged grids)");
    }
"""
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "PickerSelectionFixture.java")
    java.write_text(fixture + actual + "\n}\n")
    subprocess.run(["java", str(java)], check=True)
