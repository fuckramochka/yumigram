#!/usr/bin/env python3
"""Exercise exact chat/story gallery menu construction and compare order/probe counts.

All albums and rows are synthetic. No Android process, gallery, files or user
selection is accessed. Optional argument points at the exact old source tree.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

base = Path(__file__).resolve().parents[2]
root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else base
prefix = root / "TMessagesProj/src/main/java/org/telegram"


def method(text, sig):
    a = text.index(sig)
    b = text.index("{", a) + 1
    d = 1
    while d:
        d += (text[b] == "{") - (text[b] == "}")
        b += 1
    return text[a:b]


chat = (prefix / "ui/Components/ChatAttachAlertPhotoLayout.java").read_text()
stories = (prefix / "ui/Stories/recorder/GalleryListView.java").read_text()
chat_method = method(chat, "private void updateAlbumsDropDown()")
story_method = method(stories, "private void updateAlbumsDropDown()")
assert "selectedAlbumEntry = dropDownAlbums.get(id - 10);" in chat
assert "final int i = a + 10;" in chat_method
assert "getPhotoEntries(album)" in story_method and "selectAlbum(album, false)" in story_method

# The baseline comparator is verbatim from both callers prior to the optimization.
old = r"""
static ArrayList<MediaController.AlbumEntry> oldOrder(ArrayList<MediaController.AlbumEntry> albums) {
    ArrayList<MediaController.AlbumEntry> dropDownAlbums = new ArrayList<>(albums);
    Collections.sort(dropDownAlbums, (o1, o2) -> {
        if (o1.bucketId == 0 && o2.bucketId != 0) {
            return -1;
        } else if (o1.bucketId != 0 && o2.bucketId == 0) {
            return 1;
        }
        int index1 = albums.indexOf(o1);
        int index2 = albums.indexOf(o2);
        if (index1 > index2) {
            return 1;
        } else if (index1 < index2) {
            return -1;
        } else {
            return 0;
        }
    });
    return dropDownAlbums;
}
"""
helper_file = prefix / "messenger/GalleryAlbumOrder.java"
helper = ("static class GalleryAlbumOrder {\n" +
          method(helper_file.read_text(), "public static ArrayList<MediaController.AlbumEntry> forDropdown(") +
          "\n}\n") if helper_file.exists() else ""

fixture = r"""
import java.util.*;

class AlbumOrderFixture {
    static int checks;
    static void require(boolean condition,String detail){
        checks++;if(!condition)throw new AssertionError(detail);
    }
    static class MediaController {
        static class PhotoEntry {}
        static class AlbumEntry {
            final int bucketId;
            final String bucketName;
            final PhotoEntry coverPhoto=new PhotoEntry();
            final ArrayList<PhotoEntry> photos=new ArrayList<>();
            final int visible;
            AlbumEntry(int bucket,String label,int count,int visible){
                bucketId=bucket;bucketName=label;this.visible=visible;
                for(int i=0;i<count;i++)photos.add(new PhotoEntry());
            }
        }
        static ArrayList<AlbumEntry> allMediaAlbums,allPhotoAlbums;
    }
    // Identity equality matches the production AlbumEntry (no equals override).
    static class CountingAlbums extends ArrayList<MediaController.AlbumEntry> {
        long probes,visits;
        int lookups;
        CountingAlbums(Collection<MediaController.AlbumEntry> c){super(c);}
        @Override public int indexOf(Object o) {
            lookups++;
            for(int i=0;i<size();i++){probes++;if(get(i)==o)return i;}
            return -1;
        }
        @Override public Iterator<MediaController.AlbumEntry> iterator(){
            Iterator<MediaController.AlbumEntry> base=super.iterator();
            return new Iterator<MediaController.AlbumEntry>(){
                public boolean hasNext(){return base.hasNext();}
                public MediaController.AlbumEntry next(){visits++;return base.next();}
            };
        }
        void clearCounts(){probes=lookups=0;visits=0;}
    }
    interface Listener{void onClick(Object v);}
    static class AlbumButton {
        final Object cover;
        final String name;
        final int count;
        Listener listener;
        AlbumButton(Object ctx,Object cover,String name,int count,Object rp){
            this.cover=cover;this.name=name;this.count=count;
        }
        void setOnClickListener(Listener listener){this.listener=listener;}
    }
    static class Popup {
        final ArrayList<AlbumButton> rows=new ArrayList<>();
        void addView(AlbumButton b){rows.add(b);}
    }
    static class Container {
        final Popup popup=new Popup();int toggles,closes,removals;
        void removeAllSubItems(){popup.rows.clear();removals++;}
        Popup getPopupLayout(){return popup;}
        void toggleSubMenu(){toggles++;}
        void closeSubMenu(){closes++;}
    }
    static class Label {
        Object right;
        void setCompoundDrawablesWithIntrinsicBounds(Object l,Object t,Object r,Object b){right=r;}
    }
    static class Chat {
        boolean mediaEnabled=true,loadAll=true;
        final Container dropDownContainer=new Container();
        final Label dropDown=new Label();
        final Object dropDownDrawable=new Object(),resourcesProvider=new Object();
        ArrayList<MediaController.AlbumEntry> dropDownAlbums;
        MediaController.AlbumEntry chosen;
        final Parent parentAlert=new Parent();
        boolean shouldLoadAllMedia(){return loadAll;}
        Object getContext(){return this;}
        class Parent {final Bar actionBar=new Bar();}
        class Bar { Menu getActionBarMenuOnItemClick(){return new Menu();} }
        class Menu { void onItemClick(int id){chosen=dropDownAlbums.get(id-10);} }
CHAT
    }
    static class Story {
        final Container dropDownContainer=new Container();
        final Label dropDown=new Label();
        final Object dropDownDrawable=new Object(),resourcesProvider=new Object();
        ArrayList<MediaController.AlbumEntry> dropDownAlbums;
        final MediaController.AlbumEntry draftsAlbum=new MediaController.AlbumEntry(-1,"drafts",0,0);
        final ArrayList<Object> drafts=new ArrayList<>();
        MediaController.AlbumEntry chosen;
        boolean animated;
        Object getContext(){return this;}
        String getString(String s){return s;}
        // Synthetic stand-in for the unmodified production filter.
        ArrayList<MediaController.PhotoEntry> getPhotoEntries(MediaController.AlbumEntry a){
            return new ArrayList<>(a.photos.subList(0,a.visible));
        }
        void selectAlbum(MediaController.AlbumEntry a,boolean animate){chosen=a;animated=animate;}
STORY
    }
    static MediaController.AlbumEntry a(int bucket,String name,int count,int visible){
        return new MediaController.AlbumEntry(bucket,name,count,visible);
    }
    static void identities(List<MediaController.AlbumEntry> actual,List<MediaController.AlbumEntry> expected,String detail){
        require(actual.size()==expected.size(),detail+" size");
        for(int i=0;i<actual.size();i++)require(actual.get(i)==expected.get(i),detail+" identity "+i);
    }
    static void menus(ArrayList<MediaController.AlbumEntry> albums, boolean mediaEnabled, boolean loadAll, boolean drafts){
        CountingAlbums input=new CountingAlbums(albums);
        List<MediaController.AlbumEntry> expected=oldOrder(input);
        input.clearCounts();
        MediaController.allMediaAlbums=input;
        MediaController.allPhotoAlbums=new CountingAlbums(albums);
        Chat chat=new Chat();chat.mediaEnabled=mediaEnabled;chat.loadAll=loadAll;
        chat.updateAlbumsDropDown();
        identities(chat.dropDownAlbums,mediaEnabled?expected:List.of(),"chat order");
        require(chat.dropDownContainer.popup.rows.size()==(mediaEnabled?expected.size():0),"chat row count");
        require((chat.dropDown.right!=null)==(mediaEnabled&&!expected.isEmpty()),"chat drawable");
        for(int i=0;i<chat.dropDownContainer.popup.rows.size();i++){
            AlbumButton b=chat.dropDownContainer.popup.rows.get(i);
            var album=expected.get(i);
            require(b.cover==album.coverPhoto&&b.name.equals(album.bucketName)&&b.count==album.photos.size(),"chat preview");
            b.listener.onClick(null);require(chat.chosen==album,"chat index+10 selection");
        }
        require(chat.dropDownContainer.toggles==chat.dropDownContainer.popup.rows.size(),"chat toggles");
        CountingAlbums chosen=(CountingAlbums)(loadAll?MediaController.allMediaAlbums:MediaController.allPhotoAlbums);
        require(chosen.lookups==0,"chat must not re-scan original indices");
        require(chosen.visits==(mediaEnabled?2L*albums.size():0),"chat exactly two linear passes");
        identities(input,albums,"source list unchanged");
        input.clearCounts();
        Story story=new Story();
        if(drafts){story.drafts.add(new Object());story.drafts.add(new Object());}
        story.updateAlbumsDropDown();
        ArrayList<MediaController.AlbumEntry> withDrafts=new ArrayList<>(expected);
        if(drafts)withDrafts.add(withDrafts.isEmpty()?0:1,story.draftsAlbum);
        identities(story.dropDownAlbums,withDrafts,"story order including draft");
        require((story.dropDown.right!=null)==!withDrafts.isEmpty(),"story drawable unchanged");
        int row=0;
        for(var album:withDrafts){
            if(album!=story.draftsAlbum&&album.visible==0)continue;
            AlbumButton b=story.dropDownContainer.popup.rows.get(row++);
            require(b.cover==album.coverPhoto,"story original cover");
            require(b.count==(album==story.draftsAlbum?2:album.visible),"story original filtered count/drafts");
            require(b.name.equals(album==story.draftsAlbum?"StoryDraftsAlbum":album.bucketName),"story row name");
            b.listener.onClick(null);require(story.chosen==album&&!story.animated,"story direct original selection");
        }
        require(row==story.dropDownContainer.popup.rows.size()&&story.dropDownContainer.closes==row,"story filtered rows/close");
        require(input.lookups==0&&input.visits==2L*albums.size(),"story exactly two linear passes");
        identities(input,albums,"story source list unchanged");
    }
    public static void main(String[] args){
        var albums=new ArrayList<MediaController.AlbumEntry>();
        albums.add(a(2,"camera",4,3));
        albums.add(a(0,"All photos",3,3));
        albums.add(a(5,"empty after filter",2,0));
        albums.add(a(0,"All media",8,7));
        albums.add(a(2,"distinct same id",2,2));
        albums.add(a(0,"All videos",5,4));
        for(boolean enabled:new boolean[]{true,false})
            for(boolean loadAll:new boolean[]{true,false})
                for(boolean drafts:new boolean[]{true,false})
                    menus(albums,enabled,loadAll,drafts);
        menus(new ArrayList<>(),true,true,false);
        menus(new ArrayList<>(),true,true,true);
        menus(new ArrayList<>(List.of(a(8,"single",1,1))),true,true,true);
        Random random=new Random(83271);
        for(int n=0;n<80;n++){
            var input=new ArrayList<MediaController.AlbumEntry>();
            for(int i=0;i<n;i++)input.add(a(random.nextInt(6),"row"+i,1,i%3==0?0:1));
            menus(input,true,true,n%2==0);
        }
        // Exact same-group sequence is typical after aggregate-first load.
        for(int n:new int[]{10,100,1000,5000}){
            var input=new ArrayList<MediaController.AlbumEntry>();
            for(int i=0;i<n;i++)input.add(a(i+1,"album"+i,1,1));
            CountingAlbums list=new CountingAlbums(input);
            var expected=oldOrder(list);
            long baseline=list.probes;int calls=list.lookups;
            require(calls==2*(n-1)&&baseline==(long)n*n-1,"baseline quadratic probes "+baseline);
            list.clearCounts();
            MediaController.allMediaAlbums=list;
            Chat chat=new Chat();chat.updateAlbumsDropDown();
            require(list.lookups==0&&list.visits==2L*n,"candidate linear visits");
            identities(chat.dropDownAlbums,expected,"large baseline/candidate parity");
            System.out.println(n+" albums: old "+baseline+" identity probes, new "+list.visits+" linear visits, "+list.lookups+" index lookups");
        }
        System.out.println("Gallery album order: "+checks+" assertions passed across exact chat and story menu methods");
    }
"""
fixture = fixture.replace("CHAT", chat_method).replace("STORY", story_method)
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "AlbumOrderFixture.java")
    java.write_text(fixture + old + helper + "\n}\n")
    subprocess.run(["java", str(java)], check=True)
