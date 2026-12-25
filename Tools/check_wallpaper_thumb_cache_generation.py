#!/usr/bin/env python3
"""Exact native wallpaper-thumbnail cache methods using fake bitmap/callback; no image/network/disk."""
from pathlib import Path
import re, subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
rel='TMessagesProj/src/main/java/org/telegram/messenger/ChatThemeController.java'
s=(root if root.is_file() else root/rel).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
fields=re.search(r'private final HashMap<Long, Bitmap> themeIdWallpaperThumbMap = new HashMap<>\(\);',s)[0]
g=re.search(r'private long wallpaperThumbCacheGeneration;',s)
if g:fields+='\n'+g[0]
m='\n'.join(method(s,sig) for sig in ['public void preloadAllWallpaperThumbs(boolean isDark)','public void clearWallpaperThumbImages()','public Bitmap getWallpaperThumbBitmap(long themeId)'])
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
if native.is_dir():
 j=native/'TMessagesProj/src/main/java/org/telegram'
 chat=(j/'ui/ChatActivity.java').read_text()
 sheet=(j/'ui/Components/ChatThemeBottomSheet.java').read_text()
 color=(j/'ui/ChannelColorActivity.java').read_text()
 themes=(j/'ui/ActionBar/EmojiThemes.java').read_text()
 loader=(j/'messenger/ImageLoader.java').read_text()
 assert 'showDialog(chatThemeBottomSheet, dialogInterface -> {' in method(chat,'private void showChatThemeBottomSheet()')
 assert 'clearWallpaperThumbImages();' in method(chat,'private void showChatThemeBottomSheet()')
 assert 'preloadAllWallpaperThumbs(true);' in method(sheet,'protected void onCreate(Bundle savedInstanceState)')
 assert 'preloadAllWallpaperThumbs(false);' in color
 assert 'ImageLoader.getInstance().loadImageForImageReceiver(imageReceiver);' in method(themes,'public void loadWallpaperThumb(')
 assert 'Utilities.globalQueue.postRunnable(() -> WallpaperImageStore.save(' in method(themes,'public void loadWallpaperThumb(')
 assert 'AndroidUtilities.runOnUIThread(() -> {' in method(loader,'public void setImageAndClear(final Drawable image, String decrementKey)')
java='''import java.util.*;
public class WallpaperThumbFixture{
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class Bitmap{final int id;Bitmap(int i){id=i;}}
 static class Pair{Long first;Bitmap second;Pair(long x,Bitmap y){first=x;second=y;}}
 interface Callback{void deliver(Pair pair);}
 static class EmojiThemes{final long[] ids;ArrayList<Callback> calls=new ArrayList<>();ArrayList<Integer> variants=new ArrayList<>();Pair immediate;boolean sync;
 EmojiThemes(long a,long b){ids=new long[]{a,b};}
 long getThemeId(int i){return ids[i];}void loadWallpaperThumb(int i,Callback cb){calls.add(cb);variants.add(i);if(sync)cb.deliver(immediate);}
 void deliver(int n,Pair p){calls.get(n).deliver(p);}}
 List<EmojiThemes> allChatThemes=new ArrayList<>();
'''+fields+'\n'+m+'''
 public static void main(String[] args){
  WallpaperThumbFixture a=new WallpaperThumbFixture(),b=new WallpaperThumbFixture();EmojiThemes t=new EmojiThemes(11,22),t2=new EmojiThemes(11,22);
  a.allChatThemes.add(t);b.allChatThemes.add(t2);Bitmap x=new Bitmap(1),y=new Bitmap(2),z=new Bitmap(3);
  a.preloadAllWallpaperThumbs(false);a.preloadAllWallpaperThumbs(true);ok(t.calls.size()==2&&t.variants.equals(List.of(0,1)), "native light/dark loading");
  t.deliver(0,new Pair(11,x));ok(a.getWallpaperThumbBitmap(11)==x,"native completed thumb retained");
  a.preloadAllWallpaperThumbs(false);ok(t.calls.size()==2,"native completed key avoids reload");
  b.preloadAllWallpaperThumbs(false);t2.deliver(0,new Pair(11,z));ok(b.getWallpaperThumbBitmap(11)==z,"other account independent");
  a.clearWallpaperThumbImages();ok(a.getWallpaperThumbBitmap(11)==null&&a.getWallpaperThumbBitmap(22)==null,"explicit clear empties current account");
  t.deliver(1,new Pair(22,y));ok(a.getWallpaperThumbBitmap(22)==null,"late completion cannot repopulate cleared cache");
  ok(b.getWallpaperThumbBitmap(11)==z,"clear does not touch other account");
  a.preloadAllWallpaperThumbs(true);ok(t.calls.size()==3&&t.variants.get(2)==1,"new preload after clear not suppressed");
  t.deliver(2,new Pair(22,z));ok(a.getWallpaperThumbBitmap(22)==z,"new generation completion stored");
  t.deliver(1,new Pair(22,y));ok(a.getWallpaperThumbBitmap(22)==z,"old callback cannot overwrite new completed key");
  a.clearWallpaperThumbImages();a.preloadAllWallpaperThumbs(false);a.clearWallpaperThumbImages();t.deliver(3,new Pair(11,x));ok(a.getWallpaperThumbBitmap(11)==null,"successive clear invalidates second old request");
  a.preloadAllWallpaperThumbs(false);t.deliver(4,null);ok(a.getWallpaperThumbBitmap(11)==null,"native null result ignored");a.preloadAllWallpaperThumbs(false);ok(t.calls.size()==6,"null result permits normal future preload");
  t.deliver(5,new Pair(11,null));a.preloadAllWallpaperThumbs(false);ok(t.calls.size()==6&&a.getWallpaperThumbBitmap(11)==null,"native pair with null bitmap still marks key present");
  a.clearWallpaperThumbImages();t.sync=true;t.immediate=new Pair(11,x);a.preloadAllWallpaperThumbs(false);ok(a.getWallpaperThumbBitmap(11)==x,"synchronous cache/disk completion works");
  EmojiThemes zero=new EmojiThemes(0,0);a.allChatThemes.add(zero);a.preloadAllWallpaperThumbs(false);a.preloadAllWallpaperThumbs(true);ok(zero.calls.isEmpty(),"zero theme sentinel skipped");
  a.clearWallpaperThumbImages();a.allChatThemes.clear();a.preloadAllWallpaperThumbs(true);ok(a.themeIdWallpaperThumbMap.isEmpty(),"empty theme list no work");
  System.out.println("PASS "+checks+" exact native wallpaper thumb cache lifecycle assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'WallpaperThumbFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
