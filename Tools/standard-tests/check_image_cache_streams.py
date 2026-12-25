#!/usr/bin/env python3
"""Exact ImageLoader thumbnail/cache-compress blocks and gzip method, fake handles and host gzip.
No actual media, files, Android image decoding/encoding or GPU. Whole-source inverse verifies caller behavior unchanged.
"""
from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/messenger/ImageLoader.java")
src=(Path(sys.argv[1])/rel).read_text()
thumb_old='''                FileOutputStream stream = new FileOutputStream(thumbFile);
                originalBitmap.compress(Bitmap.CompressFormat.JPEG, info.big ? 83 : 60, stream);
                try {
                    stream.close();
                } catch (Exception e) {
                    FileLog.e(e);
                }'''
thumb_new='''                FileOutputStream stream = new FileOutputStream(thumbFile);
                try {
                    originalBitmap.compress(Bitmap.CompressFormat.JPEG, info.big ? 83 : 60, stream);
                } finally {
                    try {
                        stream.close();
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                }'''
cache_old='''        FileOutputStream stream = new FileOutputStream(cacheFile);
        scaledBitmap.compress(compressFormat, quality, stream);
        if (!cache) {
            photoSize.size = (int) stream.getChannel().size();
        }
        stream.close();'''
cache_new='''        try (FileOutputStream stream = new FileOutputStream(cacheFile)) {
            scaledBitmap.compress(compressFormat, quality, stream);
            if (!cache) {
                photoSize.size = (int) stream.getChannel().size();
            }
        }'''
gzip_old='        try (GZIPInputStream gis = new GZIPInputStream(new FileInputStream(file)); BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(gis, "UTF-8"))) {'
gzip_new='''        try (FileInputStream input = new FileInputStream(file);
             GZIPInputStream gis = new GZIPInputStream(input);
             BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(gis, "UTF-8"))) {'''
legacy=src
for old,new in [(thumb_old,thumb_new),(cache_old,cache_new),(gzip_old,gzip_new)]:
    assert legacy.count(new)==1
    legacy=legacy.replace(new,old)
if len(sys.argv)>2:
    assert legacy==(Path(sys.argv[2])/rel).read_text()
def block(s,sig):
    a=s.index(sig);b=s.index("{",a)+1;n=1
    while n:n+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
java=r'''
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
class CacheStreamsFixture {
 static int checks,opens,closes,closeCalls,compresses,logs,mode,publish,remove;
 static List<String> trace=new ArrayList<>();
 static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static void reset(){opens=closes=closeCalls=compresses=logs=publish=remove=0;trace.clear();}
 static class File{String name;byte[] bytes;File(String n,byte[] b){name=n;bytes=b;}}
 static class FileInputStream extends InputStream{
   File f;int pos;boolean closed;
   FileInputStream(File f)throws IOException{if(mode==1)throw new IOException("open");this.f=f;opens++;}
   @Override public int read()throws IOException{
     if(mode==2&&pos>=10)throw new IOException("read");
     if(closed)throw new IOException("closed");
     return pos<f.bytes.length?f.bytes[pos++]&255:-1;
   }
   @Override public int read(byte[] b,int o,int n)throws IOException{
     if(mode==2&&pos>=10)throw new IOException("read");
     if(closed)throw new IOException("closed");
     if(pos>=f.bytes.length)return -1;
     int count=Math.min(n,f.bytes.length-pos);
     if(mode==2)count=Math.min(count,Math.max(1,10-pos));
     System.arraycopy(f.bytes,pos,b,o,count);pos+=count;return count;
   }
   @Override public void close()throws IOException{closeCalls++;if(closed)return;closed=true;closes++;if(mode==4)throw new IOException("close");}
 }
 static class FileOutputStream implements AutoCloseable{
   final File f;boolean closed;
   FileOutputStream(File f)throws IOException{if(mode==1)throw new IOException("open");this.f=f;opens++;trace.add("open:"+f.name);}
   FileOutputStream getChannel(){return this;}
   long size()throws IOException{check(!closed,"size while open");trace.add("size");if(mode==6)throw new IOException("size");return 12345;}
   public void close()throws IOException{closeCalls++;check(!closed,"output close once");closed=true;closes++;trace.add("close");if(mode==4||mode==5)throw new IOException("close");}
 }
 static class Bitmap{enum CompressFormat{JPEG,PNG,WEBP}
   boolean compress(CompressFormat f,int q,FileOutputStream s){check(!s.closed,"compress while open");compresses++;trace.add("compress:"+f+":"+q+":"+s.f.name);if(mode==2||mode==5)throw new IllegalStateException("compress");return mode!=3;}
 }
 static class FileLog{static void e(Throwable t){logs++;trace.add("log:"+t.getMessage()+":"+t.getSuppressed().length);}}
 static class Info{boolean big;Info(boolean b){big=b;}}
 static class PhotoSize{int size=77;}
'''
java+="static void newThumb(File thumbFile,Bitmap originalBitmap,Info info){try{"+thumb_new+"publish++;}catch(Throwable e){FileLog.e(e);remove++;}}\n"
java+="static void oldThumb(File thumbFile,Bitmap originalBitmap,Info info){try{"+thumb_old+"publish++;}catch(Throwable e){FileLog.e(e);remove++;}}\n"
java+="static void newCache(File cacheFile,Bitmap scaledBitmap,Bitmap.CompressFormat compressFormat,int quality,boolean cache,PhotoSize photoSize)throws IOException{"+cache_new+"}\n"
java+="static void oldCache(File cacheFile,Bitmap scaledBitmap,Bitmap.CompressFormat compressFormat,int quality,boolean cache,PhotoSize photoSize)throws IOException{"+cache_old+"}\n"
java+=block(src,"public static String decompressGzip(").replace(" decompressGzip("," newGzip(",1)
java+=block(legacy,"public static String decompressGzip(").replace(" decompressGzip("," oldGzip(",1)
java+=r'''
 static List<String> work(){return trace.stream().filter(t->t.startsWith("open:")||t.startsWith("compress:")||t.equals("size")).toList();}
 static byte[] gzip(String s)throws IOException{java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();try(GZIPOutputStream g=new GZIPOutputStream(b)){g.write(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));}return b.toByteArray();}
 public static void main(String[] args)throws Exception{
   int closed=0;
   for(boolean big:new boolean[]{false,true})for(int m=0;m<7;m++){
     mode=m;reset();oldThumb(new File("thumb",null),new Bitmap(),new Info(big));var old=work();int o=opens,p=publish,r=remove,c=compresses,l=logs,oc=closes;
     reset();newThumb(new File("thumb",null),new Bitmap(),new Info(big));
     check(work().equals(old)&&opens==o&&compresses==c,"thumb same work");
     check(publish==p&&remove==r,"thumb publish/error same");
     check(closes==opens,"thumb all opened closed");
     check(logs==l+(m==5?1:0),"existing close log semantics");
     if(m==2||m==5)check(oc==0&&closes==1,"historical compressor failure leaks");
     closed+=closes;
   }
   for(boolean cache:new boolean[]{false,true})for(Bitmap.CompressFormat f:Bitmap.CompressFormat.values())for(int m=0;m<7;m++){
     mode=m;reset();var a=new PhotoSize();String ae="";
     try{oldCache(new File("cache",null),new Bitmap(),f,83,cache,a);}catch(Exception e){ae=e.getMessage();}
     var old=work();int o=opens,c=compresses,oc=closes;reset();var b=new PhotoSize();String be="";
     try{newCache(new File("cache",null),new Bitmap(),f,83,cache,b);}catch(Exception e){be=e.getMessage();}
     check(opens==o&&compresses==c&&old.equals(work()),"cache exact call order");
     check(a.size==b.size&&ae.equals(be),"size/exception parity");
     check(closes==opens,"cache all opened closed");
     if((m==2||m==5||m==6&&!cache)&&o>0)check(oc==0,"historical compute failure leaks");
     closed+=closes;
   }
   byte[] valid=gzip("one\ntwo\r\nкиїв\n");byte[] bad={1,2,3};byte[] truncated=Arrays.copyOf(valid,5);
   for(byte[] bytes:new byte[][]{valid,bad,truncated,new byte[0],Arrays.copyOf(valid,valid.length-3)})for(int m:new int[]{0,1,2,4}){
     mode=m;reset();String a=oldGzip(new File("gzip",bytes));int o=opens,oc=closes;
     reset();String b=newGzip(new File("gzip",bytes));check(a.equals(b),"gzip same text/empty");
     check(opens==o&&closes==opens,"gzip raw handle closed exactly once");
     if(oc<o)check(closes==1,"historical header failure fixed");
     closed+=closes;
   }
   mode=0;reset();check(newGzip(null).equals("")&&opens==0,"null gzip no open");
   check(newGzip(new File("gzip",valid)).equals("onetwoкиїв"),"actual host gzip UTF-8 newline normalization");
   check(closes==1&&closeCalls>=1,"idempotent wrapper/raw close one underlying resource");
   System.out.println("PASS "+checks+" ImageLoader stream/format/size/publish/text assertions; closed "+closed+" synthetic handles");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"CacheStreamsFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"CacheStreamsFixture"],check=True)
