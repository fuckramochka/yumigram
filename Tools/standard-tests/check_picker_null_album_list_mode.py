#!/usr/bin/env python3
"""Actual document list-mode menu, click and adapter routing with synthetic albums.

No gallery, user media, network, external app, or Android process is accessed.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/PhotoPickerActivity.java").read_text()


def block(text, anchor):
    a = text.index(anchor)
    b = text.index("{", a) + 1
    d = 1
    while d:
        d += (text[b] == "{") - (text[b] == "}")
        b += 1
    return text[a:b]


create = source[source.index("public View createView(Context context)"): ]
click = block(create, "public void onItemClick(int id)")
menu = block(create[create.index("actionBar.setActionBarMenuOnItemClick("):], "if (isDocumentsPicker)")
adapter = source[source.index("private class ListAdapter extends RecyclerListView.SelectionAdapter"):]
types = block(adapter, "public int getItemViewType(int position)")
count = block(adapter, "public int getItemCount()")
span = block(create, "public int getSpanSize(int position)")
if "private boolean canUseListSort()" in source:
    helpers = block(source, "private boolean canUseListSort()") + "\n" + block(source, "private boolean isListSortActive()")
    # Actual measurement, media click and long-click routes all share the predicate.
    assert "if (isListSortActive()) {\n                    layoutManager.setSpanCount(1);" in source
    assert "if (isListSortActive()) {\n                onListItemClick(view, arrayList.get(position));" in source
    assert "if (isListSortActive()) {\n                    onListItemClick(view, selectedAlbum.photos.get(position));" in source
else:
    # The previous version used the raw flag. Allow baseline execution.
    helpers = "private boolean canUseListSort(){return isDocumentsPicker;} private boolean isListSortActive(){return listSort;}"
assert "MediaController.PhotoEntry photoEntry = selectedAlbum.photos.get(position);" in adapter
assert "if (selectedAlbum == null)" in create and "SearchImagesTitle" in create

fixture = r"""
import java.util.*;
class PickerNullAlbumFixture {
    static final int change_sort=1,open_in=2;
    static int assertions;
    static void require(boolean condition,String detail){
        assertions++;if(!condition)throw new AssertionError(detail);
    }
    static class R {
        static class drawable {
            static final int ic_ab_other=100,msg_media=101,msg_list=102,msg_openin=103;
        }
        static class string {
            static final int ShowAsGrid=1,ShowAsList=2,OpenInExternalApp=3;
        }
    }
    static class LocaleController {
        static String getString(int i){return switch(i){case 1->"grid";case 2->"list";default->"external";};}
    }
    static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}
    static class AndroidUtilities {static int dp(int n){return n;}}
    static class ChatAttachAlertPhotoLayout {static final int PADDING=4,GAP=2;}
    static class ActionBarMenuSubItem {
        final int id;String text;int icon;
        ActionBarMenuSubItem(int id,int icon,String text){this.id=id;this.icon=icon;this.text=text;}
        void setText(String text){this.text=text;}
        void setIcon(int icon){this.icon=icon;}
    }
    static class ActionBarMenuItem {
        interface ActionBarSubMenuItemDelegate {void onShowSubMenu();void onHideSubMenu();}
        ActionBarSubMenuItemDelegate delegate;
        final LinkedHashMap<Integer,ActionBarMenuSubItem> items=new LinkedHashMap<>();
        void setSubMenuDelegate(ActionBarSubMenuItemDelegate d){delegate=d;}
        ActionBarMenuSubItem addSubItem(int id,int icon,String text){
            var sub=new ActionBarMenuSubItem(id,icon,text);items.put(id,sub);return sub;
        }
        void show(){if(delegate!=null)delegate.onShowSubMenu();}
    }
    static class ActionBarMenu {
        ActionBarMenuItem item;
        ActionBarMenuItem addItem(int id,int icon){item=new ActionBarMenuItem();return item;}
    }
    static class ActionBar {
        final ActionBarMenu menu=new ActionBarMenu();
        ActionBarMenu createMenu(){return menu;}
    }
    static class ListView {
        int paddingChanges,stops,top,bottom,left,right;
        void setPadding(int l,int t,int r,int b){paddingChanges++;left=l;top=t;right=r;bottom=b;}
        void stopScroll(){stops++;}
    }
    static class LayoutManager {
        int scrolls,spanCount=123;
        void scrollToPositionWithOffset(int pos,int offset){require(pos==0&&offset==0,"native scroll reset");scrolls++;}
        int getSpanCount(){return spanCount;}
    }
    static class ListAdapter {
        int notifications;
        final PickerNullAlbumFixture owner;
        ListAdapter(PickerNullAlbumFixture owner){this.owner=owner;}
        void notifyDataSetChanged(){notifications++;}
        int getItemViewType(int p){return owner.getItemViewType(p);}
    }
    static class Delegate {int opens;void onOpenInPressed(){opens++;}}
    static class Album {final List<Object> photos=new ArrayList<>();Album(int n){for(int i=0;i<n;i++)photos.add(new Object());}}
    boolean isDocumentsPicker,listSort,imageSearchEndReached;
    Album selectedAlbum;
    String lastSearchString;
    final ArrayList<Object> searchResult=new ArrayList<>();
    final ArrayList<String> recentSearches=new ArrayList<>();
    final ActionBar actionBar=new ActionBar();
    ActionBarMenuSubItem showAsListItem;
    final ListView listView=new ListView();
    final LayoutManager layoutManager=new LayoutManager();
    final ListAdapter listAdapter=new ListAdapter(this);
    Delegate delegate=new Delegate();
    int finishes,itemSize=40,itemsPerRow=3;
    void finishFragment(){finishes++;}
    int dp(int x){return x;}
HELPERS
CLICK
TYPES
COUNT
SPAN
    void createDocumentMenu(){
MENU
    }
    void noMutation(String detail,int padding,int stops,int scrolls,int notifications){
        require(listView.paddingChanges==padding&&listView.stops==stops&&layoutManager.scrolls==scrolls&&listAdapter.notifications==notifications,detail+" stale list command cannot mutate layout");
    }
    void checkType(int position,int expected,String detail){
        int actual=getItemViewType(position);
        require(actual==expected,detail+" type "+actual+" expected "+expected);
        if(actual==2)require(selectedAlbum!=null&&selectedAlbum.photos.get(position)!=null,"document row binder always has a matching local album");
    }
    static PickerNullAlbumFixture docs(Album album){
        var p=new PickerNullAlbumFixture();p.isDocumentsPicker=true;p.selectedAlbum=album;p.createDocumentMenu();return p;
    }
    static void external(PickerNullAlbumFixture p){
        int finishes=p.finishes,opens=p.delegate.opens;
        p.onItemClick(open_in);
        require(p.delegate.opens==opens+1&&p.finishes==finishes+1,"external app callback+finish preserved");
    }
    public static void main(String[]args){
        // Source-reachable native document Gallery row can pass a null album.
        var p=docs(null);
        p.recentSearches.addAll(List.of("one","two"));
        require(p.getItemCount()==4,"original recent rows + separator/clear count");
        p.onItemClick(change_sort);
        // In the original version this selected type 2, which dereferences selectedAlbum in its binder.
        checkRecent(p,"null album after list command");
        require(!p.isListSortActive()&&!p.listSort,"stale list command ignored for null album");
        p.noMutation("null album",0,0,0,0);
        require(p.actionBar.menu.item.items.keySet().equals(Set.of(open_in)),"null album must not expose list toggle");
        require(p.showAsListItem==null&&p.actionBar.menu.item.delegate==null,"no absent submenu delegate/item");
        p.actionBar.menu.item.show();
        // Defensive guards also reject a hypothetical stale raw flag.
        p.listSort=true;require(!p.isListSortActive(),"raw stale list flag cannot activate list mode");
        checkRecent(p,"stale flag recent");
        p.recentSearches.clear();p.lastSearchString="query";p.searchResult.add(new Object());p.searchResult.add(new Object());
        p.imageSearchEndReached=false;require(p.getItemCount()==3,"two search results and native loading row");
        p.checkType(0,0,"search result");p.checkType(1,0,"search result");p.checkType(2,1,"search loading");
        require(p.getSpanSize(0)==42,"search result original tile span");
        require(p.getSpanSize(2)==123,"search loading original full span");
        p.imageSearchEndReached=true;require(p.getItemCount()==2,"remote end count unchanged");
        p.searchResult.clear();require(p.getItemCount()==0,"empty search unchanged");
        external(p);
        // Real local album retains every original list/grid toggle and button.
        p=docs(new Album(4));
        require(new ArrayList<>(p.actionBar.menu.item.items.keySet()).equals(List.of(change_sort,open_in)),"real album keeps menu order");
        require(p.showAsListItem!=null&&p.actionBar.menu.item.delegate!=null,"real album has valid submenu");
        p.actionBar.menu.item.show();require(p.showAsListItem.text.equals("list")&&p.showAsListItem.icon==R.drawable.msg_list,"native initial list menu");
        require(p.getItemCount()==4,"album item count");
        for(int i=0;i<4;i++)p.checkType(i,0,"initial album grid");
        p.onItemClick(change_sort);require(p.listSort&&p.isListSortActive(),"valid album list toggle");
        require(p.listView.paddingChanges==1&&p.listView.top==0&&p.listView.bottom==48&&p.listView.stops==1&&p.listAdapter.notifications==1,"native list toggle padding/scroll/notify");
        for(int i=0;i<4;i++)p.checkType(i,2,"album document row");
        require(p.getSpanSize(0)==123,"real list full span");
        p.actionBar.menu.item.show();require(p.showAsListItem.text.equals("grid")&&p.showAsListItem.icon==R.drawable.msg_media,"native grid switch label");
        p.onItemClick(change_sort);require(!p.isListSortActive()&&!p.listSort,"valid album grid restoration");
        require(p.listView.paddingChanges==2&&p.listView.left==4&&p.listView.top==4&&p.listView.bottom==50&&p.listView.stops==2&&p.layoutManager.scrolls==2&&p.listAdapter.notifications==2,"native grid restore unchanged");
        for(int i=0;i<4;i++)p.checkType(i,0,"restored album grid");
        external(p);
        p=docs(new Album(0));p.onItemClick(change_sort);require(p.isListSortActive()&&p.getItemCount()==0,"empty but real album still supports harmless list layout");
        // A non-document album never exposes list mode or responds to stale menu commands.
        p=new PickerNullAlbumFixture();p.selectedAlbum=new Album(2);p.createDocumentMenu();
        require(p.actionBar.menu.item==null,"ordinary picker still has no document menu");
        p.onItemClick(change_sort);require(!p.isListSortActive()&&!p.listSort,"ordinary picker stale list command ignored");
        p.noMutation("ordinary picker",0,0,0,0);
        p.listSort=true;for(int i=0;i<2;i++)p.checkType(i,0,"ordinary album stale flag remains grid");
        System.out.println("Picker null album list mode: "+assertions+" actual menu/click/adapter assertions passed");
    }
    static void checkRecent(PickerNullAlbumFixture p,String detail){
        p.checkType(0,3,detail);p.checkType(1,3,detail);
        p.checkType(2,4,detail+" separator");p.checkType(3,3,detail+" clear");
        require(p.getSpanSize(0)==123,detail+" recent row full span");
    }
"""
fixture = fixture.replace("HELPERS",helpers).replace("CLICK",click).replace("TYPES",types).replace("COUNT",count).replace("SPAN",span).replace("MENU",menu)
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp,"PickerNullAlbumFixture.java")
    java.write_text(fixture + "\n}\n")
    subprocess.run(["java",str(java)],check=True)
