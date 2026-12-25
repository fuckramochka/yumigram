#!/usr/bin/env python3
"""Exact native web picker response callback + adapter count, fake ordered rows.
No Android execution, actual network/provider/media/history/files."""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
path="TMessagesProj/src/main/java/org/telegram/ui/PhotoPickerActivity.java"
source=(root/path).read_text()

a=source.index("            if (searchResultsDestroyed || token != lastSearchToken)", source.index("final int token = ++lastSearchToken;"))
b=source.index("        }));",a)
callback=source[a:b]
a=source.index("public int getItemCount()", source.index("private class ListAdapter extends RecyclerListView.SelectionAdapter"))
b=source.index("{",a)+1
depth=1
while depth:
    depth+=(source[b]=="{")-(source[b]=="}")
    b+=1
count=source[a:b]

if len(sys.argv)>2:
    baseline=(Path(sys.argv[2])/path).read_text()
    restored=source.replace("            boolean hadLoadingRow = oldCount > 0 && !imageSearchEndReached;\n","",1).replace(
        """            }
            boolean hasLoadingRow = !searchResult.isEmpty() && !imageSearchEndReached;
            // New results are inserted before an existing loading row, which moves to the end.
            if (hadLoadingRow && !hasLoadingRow) {
                listAdapter.notifyItemRemoved(searchResult.size());
            } else if (!hadLoadingRow && hasLoadingRow) {
                listAdapter.notifyItemInserted(searchResult.size());""",
        """            } else if (imageSearchEndReached) {
                listAdapter.notifyItemRemoved(searchResult.size() - 1);""",1)
    assert restored==baseline,"unrelated provider, data, or lifecycle code changed"

fixture=r"""
import java.util.*;

class PickerSearchFooterFixture {
    static int checks, scenarios;
    static final String FOOTER="<footer>";
    static void require(boolean value,String message) {
        checks++;
        if(!value)throw new AssertionError(message);
    }
    static class TLRPC {
        static class DocumentAttribute {int w,h;}
        static class TL_documentAttributeImageSize extends DocumentAttribute {}
        static class TL_documentAttributeVideo extends DocumentAttribute {}
        static class PhotoSize {int w,h,size;}
        static class Photo {ArrayList<PhotoSize> sizes=new ArrayList<>();}
        static class Document {
            ArrayList<DocumentAttribute> attributes=new ArrayList<>();
            ArrayList<PhotoSize> thumbs=new ArrayList<>();
            int flags;
        }
        static class Content {ArrayList<DocumentAttribute> attributes=new ArrayList<>();int size;String url;}
        static class BotInlineResult {String id,type;Document document;Photo photo;Content content,thumb;}
        static class messages_BotResults {
            ArrayList<BotInlineResult> results=new ArrayList<>();
            String next_offset; long query_id;
        }
    }
    static class UserObject {static String getPublicUsername(Object user){return "synthetic";}}
    static class AndroidUtilities {static int getPhotoSize(){return 100;}}
    static class FileLoader {
        static TLRPC.PhotoSize getClosestPhotoSizeWithSize(ArrayList<TLRPC.PhotoSize> sizes,int size){return sizes.isEmpty()?null:sizes.get(0);}
        static TLRPC.PhotoSize getClosestPhotoSizeWithSize(ArrayList<TLRPC.PhotoSize> sizes,int size,boolean flag){return getClosestPhotoSizeWithSize(sizes,size);}
    }
    static class MediaController {
        static class SearchImage {
            int width,height,size,type;
            TLRPC.PhotoSize photoSize,thumbPhotoSize;
            TLRPC.Document document;
            TLRPC.Photo photo;
            String thumbUrl,imageUrl,id;
            TLRPC.BotInlineResult inlineResult;
            HashMap<String,String> params;
        }
    }
    static class Album {List<Object> photos=new ArrayList<>();}
    static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}
    static class EmptyView {
        int updates; boolean last;
        void showProgress(boolean show){updates++;last=show;}
    }
    boolean searchResultsDestroyed, imageSearchEndReached,searching=true;
    int lastSearchToken=1,itemSize=100;
    String lastSearchString="synthetic query",nextImagesSearchOffset="previous";
    Album selectedAlbum;
    final ArrayList<MediaController.SearchImage> searchResult=new ArrayList<>();
    final HashMap<String,MediaController.SearchImage> searchResultKeys=new HashMap<>();
    final List<String> recentSearches=new ArrayList<>(),history=new ArrayList<>();
    final EmptyView emptyView=new EmptyView();
    void addToRecentSearches(String query){history.add(query);}
    final ListAdapter listAdapter=new ListAdapter();

    class ListAdapter {
        final ArrayList<String> presented=new ArrayList<>();
        final ArrayList<String> events=new ArrayList<>();
COUNT
        void notifyItemRangeInserted(int start,int length){
            require(start>=0&&start<=presented.size()&&length>0&&start+length<=getItemCount(),"native inserted range bounds "+start+" "+length);
            for(int i=0;i<length;i++){
                int at=start+i;
                presented.add(at,at<searchResult.size()?searchResult.get(at).id:FOOTER);
            }
            events.add("insert "+start+" "+length);
        }
        void notifyItemInserted(int position){notifyItemRangeInserted(position,1);}
        void notifyItemRemoved(int position){
            require(position>=0&&position<presented.size(),"invalid RecyclerView remove("+position+") from "+presented);
            require(FOOTER.equals(presented.get(position)),"wrong row removed: "+presented+" at "+position);
            presented.remove(position);
            events.add("remove "+position);
        }
    }
    void acceptedResponse(int token,Object response,Object error,boolean gif){
        String query="synthetic query"; Object user=new Object();
CALLBACK
    }
    void oldRow(String id){
        var image=new MediaController.SearchImage();image.id=id;
        searchResult.add(image);searchResultKeys.put(id,image);listAdapter.presented.add(id);
    }
    static TLRPC.BotInlineResult row(String id,boolean gif,int variant){
        var row=new TLRPC.BotInlineResult();row.id=id;row.type=gif?"gif":"photo";
        switch(variant){
            case 0: row.content=new TLRPC.Content();row.content.url="synthetic";break;
            case 1: if(gif){row.document=new TLRPC.Document();row.photo=new TLRPC.Photo();row.photo.sizes.add(new TLRPC.PhotoSize());}
                    else {row.photo=new TLRPC.Photo();row.photo.sizes.add(new TLRPC.PhotoSize());}
                    break;
            case 2: row.type="invalid";row.content=new TLRPC.Content();break;
            case 3: break;
        }
        return row;
    }
    static void scenario(int old,boolean footer,int added,int duplicate,int invalid,boolean gif,String offset,boolean error,boolean stale,boolean destroyed){
        scenarios++;
        var p=new PickerSearchFooterFixture();
        for(int i=0;i<old;i++)p.oldRow("old"+i);
        p.imageSearchEndReached=!footer;
        if(footer)p.listAdapter.presented.add(FOOTER);
        require(p.listAdapter.getItemCount()==p.listAdapter.presented.size(),"actual before adapter count");
        var response=new TLRPC.messages_BotResults();response.next_offset=offset;
        for(int i=0;i<duplicate&&old>0;i++)response.results.add(row("old"+(i%old),gif,0));
        for(int i=0;i<added;i++){
            response.results.add(row("new"+i,gif,i%2));
            response.results.add(row("new"+i,gif,i%2)); // native duplicate in same response
        }
        for(int i=0;i<invalid;i++)response.results.add(row("invalid"+i,gif,2+i%2));
        p.searchResultsDestroyed=destroyed;
        p.acceptedResponse(stale?0:1,error?null:response,error?new Object():null,gif);
        boolean accepted=!stale&&!destroyed, success=accepted&&!error;
        int wantAdded=success?added:0;
        boolean newFooter=success?added>0&&offset!=null:footer;
        var expected=new ArrayList<String>();
        for(int i=0;i<old;i++)expected.add("old"+i);
        for(int i=0;i<wantAdded;i++)expected.add("new"+i);
        if(newFooter)expected.add(FOOTER);
        require(p.listAdapter.presented.equals(expected),"presented rows differ: "+p.listAdapter.presented+" expected "+expected);
        require(p.listAdapter.getItemCount()==expected.size(),"actual after adapter count");
        require(p.searchResult.size()==old+wantAdded&&p.searchResultKeys.size()==old+wantAdded,"native dedup/filter result shape");
        var expectedEvents=new ArrayList<String>();
        if(wantAdded>0)expectedEvents.add("insert "+old+" "+wantAdded);
        if(footer&&!newFooter)expectedEvents.add("remove "+(old+wantAdded));
        if(!footer&&newFooter)expectedEvents.add("insert "+(old+wantAdded)+" 1");
        require(p.listAdapter.events.equals(expectedEvents),"exact notification sequence "+p.listAdapter.events+" expected "+expectedEvents);
        require(p.history.size()==(accepted?1:0)&&p.searching==!accepted,"native history and searching");
        require(Objects.equals(p.nextImagesSearchOffset,success?offset:"previous"),"native offset semantics including empty offset");
        require(p.imageSearchEndReached==!newFooter,"native end state");
        require(p.emptyView.updates==(accepted&&old+wantAdded==0?1:0)&&!p.emptyView.last,"native empty view progress");
    }
    public static void main(String[] args){
        // Exact baseline emits notifyItemRemoved(-1) when initial response contains no usable rows.
        scenario(0,false,0,0,0,false,null,false,false,false);
        for(int old:new int[]{0,1,2,7})for(boolean footer:new boolean[]{false,true})
        if(old>0||!footer)for(int added:new int[]{0,1,3})for(int duplicate:new int[]{0,2})
        for(int invalid:new int[]{0,2})for(boolean gif:new boolean[]{false,true})
        for(String offset:new String[]{null,"","next"})for(boolean error:new boolean[]{false,true})
        for(int state=0;state<3;state++)scenario(old,footer,added,duplicate,invalid,gif,offset,error,state==1,state==2);
        // Ordinary album and recent-list item count stay native.
        var p=new PickerSearchFooterFixture();
        p.lastSearchString=null;p.recentSearches.add("recent");
        require(p.listAdapter.getItemCount()==3,"native recent headers");
        p.selectedAlbum=new Album();p.selectedAlbum.photos.add(new Object());
        require(p.listAdapter.getItemCount()==1,"native local album count");
        System.out.println("Picker accepted search footer: "+scenarios+" scenarios, "+checks+" assertions passed");
    }
}
"""
fixture=fixture.replace("COUNT",count).replace("CALLBACK",callback)
with tempfile.TemporaryDirectory() as temp:
    java=Path(temp,"PickerSearchFooterFixture.java");java.write_text(fixture)
    subprocess.run(["java",str(java)],check=True)
