#!/usr/bin/env python3
"""Actual archive-hit raster path with inert fake streams and fake decoder; no images, files or web."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
j='TMessagesProj/src/main/java/org/telegram'
rel=j+'/ui/web/WebInstantView.java'
s=(root if root.is_file() else root/rel).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
full=method(s,'private void loadPhotoInternal(')
prefix=full[:full.index('            if (loadedPhotos.containsKey(photo.url))')]
suffix=full[full.rindex('        } catch (Exception e) {'):]
archive=prefix+'            throw new AssertionError("fixture archive-hit path only");\n'+suffix
helper=method(s,'private static Bitmap decodeArchiveRaster(') if 'private static Bitmap decodeArchiveRaster(' in s else ''
if native.is_dir():
 mhtml=(native/(j+'/ui/web/MHTML.java')).read_text()
 assert 'new BoundedInputStream(file, start, end)' in method(mhtml,'public InputStream getRawInputStream()')
 assert 'new BufferedInputStream(getRawInputStream())' in method(mhtml,'public InputStream getInputStream()')
 assert 'class BoundedInputStream extends FileInputStream' in mhtml
 assert 'class QuotedPrintableInputStream extends FilterInputStream' in mhtml
java='''import java.io.*;import java.util.*;
public class ArchiveRasterFixture{
 static int checks,opened,closed,live,peak,bounds,fullDecode,svg;static ArrayList<String> events=new ArrayList<>();static ArrayList<Throwable> errors=new ArrayList<>();
 static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class FileLog{static void e(Throwable e){errors.add(e);}}
 static class Bitmap{int width,height;Bitmap(int w,int h){width=w;height=h;}}
 static class FakeStream extends InputStream{MHTML.Entry entry;boolean isClosed;FakeStream(MHTML.Entry e){entry=e;opened++;live++;peak=Math.max(peak,live);events.add("open");}
  public int read(){throw new AssertionError("fake decoder only");}
  public void close() throws IOException{ok(!isClosed,"owned stream closed once");isClosed=true;closed++;live--;events.add("close");if(entry.closeError)throw new IOException("close");if(entry.closeRuntime)throw new IllegalStateException("close-runtime");}}
 static class BitmapFactory{
  static class Options{boolean inJustDecodeBounds;int outWidth,outHeight;}
  static Bitmap decodeStream(InputStream s,Object unused,Options o){FakeStream input=(FakeStream)s;ok(input!=null&&!input.isClosed&&o.inJustDecodeBounds,"live bounds input");bounds++;events.add("bounds");if(input.entry.boundsError)throw new IllegalStateException("bounds");o.outWidth=input.entry.width;o.outHeight=input.entry.height;return null;}
  static Bitmap decodeStream(InputStream s){FakeStream input=(FakeStream)s;ok(input!=null&&!input.isClosed,"live full input");fullDecode++;events.add("full");if(input.entry.fullError)throw new IllegalStateException("full");return input.entry.nullBitmap?null:new Bitmap(input.entry.width,input.entry.height);}
 }
 static class SvgHelper{static Bitmap getBitmap(InputStream s,int w,int h,boolean b){svg++;events.add("svg");try{s.close();}catch(IOException e){throw new RuntimeException(e);}return new Bitmap(w,h);}}
 static class MHTML{Map<String,Entry> entriesByLocation=new HashMap<>();static class Entry{String type="image/png";int width=640,height=480;boolean closeError,closeRuntime,boundsError,fullError,nullBitmap,openError;int attempts;
   String getType(){return type;}InputStream getInputStream()throws IOException{attempts++;if(openError)throw new IOException("open");return new FakeStream(this);}}}
 static class TL_iv{static class textImage{int w,h;}}
 static class WebPhoto{Set<String> urls=new LinkedHashSet<>(List.of("fixture"));String url="fixture";int w,h;TL_iv.textImage inlineImage=new TL_iv.textImage();}
 static class ImageReceiver{Bitmap result;int sets;void setImageBitmap(Bitmap b){events.add("set");sets++;result=b;}}
 MHTML mhtml=new MHTML();static int dp(int v){return v;}
'''+archive+'\n'+helper+'''
 static class Test{ArchiveRasterFixture f=new ArchiveRasterFixture();MHTML.Entry e=new MHTML.Entry();WebPhoto p=new WebPhoto();ImageReceiver receiver=new ImageReceiver();int callbacks;Test(){f.mhtml.entriesByLocation.put("fixture",e);}
  void run(){f.loadPhotoInternal(p,receiver,()->{callbacks++;events.add("size");});}
 }
 static Test fresh(){opened=closed=live=peak=bounds=fullDecode=svg=0;events.clear();errors.clear();return new Test();}
 static void closeBalance(int count){ok(opened==count&&closed==count&&live==0,"all owned archive raster streams deterministically closed");}
 static void sequence(String... expected){ok(events.equals(List.of(expected)),"native decode/size/publish order "+events);}
 public static void main(String[] args){
  Test t=fresh();t.run();closeBalance(2);sequence("open","bounds","close","size","open","full","close","set");ok(t.p.w==640&&t.p.h==480&&t.p.inlineImage.w==640&&t.p.inlineImage.h==480&&t.callbacks==1&&t.receiver.sets==1&&errors.isEmpty(),"native missing dimensions and callback");
  t=fresh();t.p.w=320;t.p.h=240;t.run();closeBalance(1);sequence("open","full","close","set");ok(t.callbacks==0&&bounds==0&&fullDecode==1,"native known size no bounds");
  t=fresh();t.p.h=240;t.run();closeBalance(2);ok(t.p.w==320&&t.p.h==240&&t.callbacks==1,"native width calculation");
  t=fresh();t.p.w=320;t.run();closeBalance(2);ok(t.p.w==320&&t.p.h==240&&t.callbacks==1,"native height calculation");
  t=fresh();t.e.width=t.e.height=-1;t.e.nullBitmap=true;t.run();closeBalance(2);ok(t.p.w==-1&&t.p.h==-1&&t.receiver.result==null&&t.receiver.sets==1&&t.callbacks==1,"native malformed image null result and sizing preserved");
  t=fresh();t.e.boundsError=true;t.run();closeBalance(1);sequence("open","bounds","close");ok(errors.size()==1&&errors.get(0).getMessage().equals("bounds")&&t.callbacks==0&&t.receiver.sets==0,"native bounds exception abort");
  t=fresh();t.e.fullError=true;t.run();closeBalance(2);sequence("open","bounds","close","size","open","full","close");ok(errors.size()==1&&errors.get(0).getMessage().equals("full")&&t.callbacks==1&&t.receiver.sets==0,"native full exception after size");
  t=fresh();t.e.openError=true;t.run();closeBalance(0);ok(errors.size()==1&&errors.get(0).getMessage().equals("open")&&t.receiver.sets==0,"native open error");
  t=fresh();t.e.closeError=true;t.run();closeBalance(2);ok(errors.size()==2&&t.receiver.sets==1&&t.callbacks==1,"close errors do not suppress successful result or callback");
  t=fresh();t.e.closeRuntime=true;t.e.fullError=true;t.run();closeBalance(2);ok(errors.size()==3&&errors.get(2).getMessage().equals("full")&&t.callbacks==1&&t.receiver.sets==0,"original decode failure retained even when close also fails");
  t=fresh();final Test callbackFault=t;t.f.loadPhotoInternal(t.p,t.receiver,()->{callbackFault.callbacks++;throw new IllegalStateException("size");});closeBalance(1);ok(errors.size()==1&&errors.get(0).getMessage().equals("size")&&t.receiver.sets==0&&fullDecode==0,"native callback throw abort before opening full");
  t=fresh();t.e.type="image/svg+xml";t.p.w=50;t.p.h=25;t.run();ok(svg==1&&bounds==0&&fullDecode==0&&t.receiver.sets==1&&t.receiver.result.width==50,"unchanged SVG caller contract");
  t=fresh();t.e.type="image/svg+xml";t.run();closeBalance(0);ok(svg==0&&t.receiver.sets==0,"native unknown SVG size skipped");
  t=fresh();for(int i=0;i<200;i++){t.p=new WebPhoto();if(i%2==0){t.p.w=320;t.p.h=240;}t.run();}closeBalance(300);ok(peak==1&&t.receiver.sets==200&&t.callbacks==100&&errors.isEmpty(),"200 synthetic images, no retained descriptor");
  System.out.println("PASS "+checks+" exact archive raster stream ownership/ordering/error assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'ArchiveRasterFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
