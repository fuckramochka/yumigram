#!/usr/bin/env python3
"""Exercise real 13.5 GalleryAlbum menu order and zero-copy Story album counting."""
from pathlib import Path
import subprocess,tempfile,sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
prefix=root/'TMessagesProj/src/main/java/org/telegram'
def method(text,sig):
 a=text.index(sig);b=text.index('{',a)+1;level=1
 while level:
  level+=(text[b]=='{')-(text[b]=='}');b+=1
 return text[a:b]
chat=(prefix/'ui/Components/ChatAttachAlertPhotoLayout.java').read_text()
story=(prefix/'ui/Stories/recorder/GalleryListView.java').read_text()
cm=method(chat,'private void updateAlbumsDropDown()')
sm=method(story,'private int getPhotoEntryCount(')
assert 'GalleryAlbumOrder.forDropdown(albums)' in cm
assert 'int photoCount = getPhotoEntryCount(album);' in method(story,'private void updateAlbumsDropDown()')
assert 'getPhotoEntries(' not in sm and 'new ArrayList' not in sm
with tempfile.TemporaryDirectory() as d:
 p=Path(d)
 def put(name,text):
  f=p/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(text);return f
 stub=put('org/telegram/messenger/MediaController.java','''package org.telegram.messenger;
import java.util.*;import org.telegram.utils.gallery.GalleryAlbum;
public class MediaController {
 public static class PhotoEntry {public boolean isVideo; public PhotoEntry(boolean video){isVideo=video;}}
 public static class AlbumEntry {
  public int bucketId;public GalleryAlbum album;public List<PhotoEntry> photos;
  public AlbumEntry(int b,GalleryAlbum a,List<PhotoEntry> p){bucketId=b;album=a;photos=p;}
 }
}''')
 test=put('Check.java','''import java.util.*;import org.telegram.messenger.*;import org.telegram.utils.gallery.*;
class Check {
 static int checks;
 static void ok(boolean x,String message){checks++;if(!x)throw new AssertionError(message);}
 static class Story {
  boolean onlyPhotos;
'''+sm+'''
 }
 static class Snapshot {List<GalleryAlbum> mediaAlbums,photoAlbums;}
 interface Click {void click(Object v);}
 static class AlbumButton {
  final Object cover; final String name; final int size; Click click;
  AlbumButton(Object ctx,Object c,String n,int s,Object r){cover=c;name=n;size=s;}
  void setOnClickListener(Click a){click=a;}
 }
 static class Menu {
  final List<AlbumButton> rows=new ArrayList<>();
  void removeAllSubItems(){rows.clear();}
  Menu getPopupLayout(){return this;}
  void addView(AlbumButton btn){rows.add(btn);}
 }
 static class Label {Object right;void setCompoundDrawablesWithIntrinsicBounds(Object a,Object b,Object c,Object d){right=c;}}
 static class Chat {
  Snapshot gallery; boolean mediaEnabled=true,all=true; ArrayList<GalleryAlbum> dropDownAlbums; final Menu dropDownContainer=new Menu();final Label dropDown=new Label();
  final Object dropDownDrawable=new Object(),resourcesProvider=new Object(); GalleryAlbum chosen; int closed;
  final Pool photoPool=new Pool();final Alert parentAlert=new Alert();
  Object getContext(){return this;}boolean shouldLoadAllMedia(){return all;}void updateHeaderTitle(boolean animated){}
  class Pool {GalleryItem get(GalleryItem x){return x;}}
  class Alert {final Bar actionBar=new Bar(),simpleActionBar=new Bar();}
  class Bar {Bar getActionBarMenuOnItemClick(){return this;}void onItemClick(int i){chosen=dropDownAlbums.get(i-10);}void closeMenuOverlay(boolean v){closed++;}}
'''+cm+'''
 }
 static GalleryAlbum album(int id,int n,int photos){
    GalleryItem[] items=new GalleryItem[n];for(int i=0;i<n;i++)items[i]=new GalleryItem(i,id,i>=photos,i,"",0,0,0,0,0);
    return new GalleryAlbum(id==0?0:3,id,"album"+id,n==0?null:items[0],items);
 }
 public static void main(String[] args){
   Random random=new Random(17); Story story=new Story();
   for(int n=0;n<120;n++)for(int photos=0;photos<=n;photos++){
    GalleryAlbum a=album(2,n,photos);
    List<MediaController.PhotoEntry> forbidden=new AbstractList<>(){public MediaController.PhotoEntry get(int i){throw new AssertionError("snapshot should not materialize entries");}public int size(){throw new AssertionError("snapshot should use raw array");}};
    var entry=new MediaController.AlbumEntry(2,a,forbidden);
    story.onlyPhotos=true;ok(story.getPhotoEntryCount(entry)==photos,"snapshot photo count");
    story.onlyPhotos=false;ok(story.getPhotoEntryCount(entry)==n,"snapshot total");
   }
   List<MediaController.PhotoEntry> legacy=List.of(new MediaController.PhotoEntry(false),new MediaController.PhotoEntry(true));
   story.onlyPhotos=true;ok(story.getPhotoEntryCount(new MediaController.AlbumEntry(1,null,legacy))==1,"legacy photos");
   story.onlyPhotos=false;ok(story.getPhotoEntryCount(new MediaController.AlbumEntry(1,null,legacy))==2,"legacy total");
   ok(story.getPhotoEntryCount(null)==0,"null album");
   for(int t=0;t<160;t++){
    ArrayList<GalleryAlbum> input=new ArrayList<>();
    for(int j=0;j<t%31;j++)input.add(album(random.nextInt(5),j%7,j%7/2));
    List<GalleryAlbum> frozen=List.copyOf(input),expected=new ArrayList<>(frozen);expected.sort(Comparator.comparingInt(a->a.bucketId==0?0:1));
    for(boolean media:new boolean[]{false,true})for(boolean all:new boolean[]{false,true}){
      Chat c=new Chat();c.mediaEnabled=media;c.all=all;c.gallery=new Snapshot();c.gallery.mediaAlbums=frozen;c.gallery.photoAlbums=frozen;c.updateAlbumsDropDown();
      ok(c.dropDownAlbums.equals(media?expected:List.of()),"stable snapshot order");
      ok(c.dropDownContainer.rows.size()==(media?expected.size():0),"rows count");
      for(int i=0;i<c.dropDownContainer.rows.size();i++){
       AlbumButton b=c.dropDownContainer.rows.get(i);GalleryAlbum a=expected.get(i);
       ok(b.cover==a.cover&&b.name.equals(a.name)&&b.size==a.size(),"preview");
       b.click.click(null);ok(c.chosen==a,"selection identity");
      }
      ok(c.closed==c.dropDownContainer.rows.size(),"close menu");
      ok(input.equals(frozen),"no mutation");
    }
   }
   Chat noSnapshot=new Chat();noSnapshot.updateAlbumsDropDown();ok(noSnapshot.dropDownAlbums.isEmpty(),"empty snapshot");
   System.out.println(checks+" actual 13.5 album order/selection and no-materialization count checks PASS");
 }
}''')
 files=[stub,test,prefix/'messenger/GalleryAlbumOrder.java',prefix/'utils/gallery/GalleryAlbum.java',prefix/'utils/gallery/GalleryItem.java']
 subprocess.run(['javac','-d',d,*map(str,files)],check=True)
 subprocess.run(['java','-cp',d,'Check'],check=True)
