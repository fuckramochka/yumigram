#!/usr/bin/env python3
"""Exact ordinary attachment thumbnail fill and edited-image compression closure.
Fake file handles/bytes/bitmap only, no real media or files. Full-source inverse preserves caller flow.
"""
from pathlib import Path
import subprocess
import tempfile
import sys
rel=Path("TMessagesProj/src/main/java/org/telegram/messenger")
root=Path(sys.argv[1])
image=(root/rel/"ImageLoader.java").read_text()
media=(root/rel/"MediaController.java").read_text()
i_old='''        try {
            RandomAccessFile f = new RandomAccessFile(file, "r");
            int len = (int) f.length();'''
i_new='''        try (RandomAccessFile f = new RandomAccessFile(file, "r")) {
            int len = (int) f.length();'''
m_old='                    resultBitmap.compress(Bitmap.CompressFormat.JPEG, highQuality ? 99 : 87, new FileOutputStream(imagePath));'
m_new='''                    try (FileOutputStream stream = new FileOutputStream(imagePath)) {
                        resultBitmap.compress(Bitmap.CompressFormat.JPEG, highQuality ? 99 : 87, stream);
                    }'''
assert image.count(i_new)==media.count(m_new)==1
legacy_image=image.replace(i_new,i_old)
legacy_media=media.replace(m_new,m_old)
if len(sys.argv)>2:
    base=Path(sys.argv[2])
    assert legacy_image==(base/rel/"ImageLoader.java").read_text()
    assert legacy_media==(base/rel/"MediaController.java").read_text()
def block(s, sig):
    a=s.index(sig);b=s.index("{",a)+1;n=1
    while n:n+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
new_fill=block(image,"public static void fillPhotoSizeWithBytes(")
old_fill=block(legacy_image,"public static void fillPhotoSizeWithBytes(")
java=r'''
import java.io.IOException;
import java.util.*;
class ImageHandleFixture {
 static int checks,opens,closes,reads,logs,mode,currentAccount,compresses;
 static List<String> trace=new ArrayList<>();
 static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class File{byte[] bytes;long length;File(byte[] b,long n){bytes=b;length=n;}}
 static class TLRPC{static class PhotoSize{byte[] bytes;File file;PhotoSize(byte[] b,File f){bytes=b;file=f;}}}
 static class UserConfig{static int selectedAccount=2;}
 static class FileLoader{
   static FileLoader getInstance(int a){currentAccount=a;return new FileLoader();}
   File getPathToAttach(TLRPC.PhotoSize p,boolean b){check(b,"native cache flag");return p.file;}
 }
 static class FileLog{static void e(Throwable e){logs++;trace.add("log:"+e.getMessage()+":"+e.getSuppressed().length);}}
 static class RandomAccessFile implements AutoCloseable{
   File file;boolean closed;
   RandomAccessFile(File f,String modeString)throws IOException{check(modeString.equals("r"),"read only");if(mode==1)throw new IOException("open");file=f;opens++;}
   long length()throws IOException{if(mode==2)throw new IOException("length");return file.length;}
   void readFully(byte[] data,int offset,int len)throws IOException{
      check(!closed,"read on open");reads++;int size=mode==3?Math.min(3,len):len;
      System.arraycopy(file.bytes,0,data,offset,size);
      if(mode==3)throw new IOException("partial");
   }
   public void close()throws IOException{check(!closed,"close once");closed=true;closes++;if(mode==4)throw new IOException("close");}
 }
 static class FileOutputStream implements AutoCloseable{
   String path;boolean closed;
   FileOutputStream(String p)throws IOException{if(mode==1)throw new IOException("open");path=p;opens++;trace.add("open:"+p);}
   public void close()throws IOException{check(!closed,"output close once");closed=true;closes++;trace.add("close:"+path);if(mode==4||mode==5)throw new IOException("close");}
 }
 static class Bitmap {
   enum CompressFormat{JPEG}
   boolean compress(CompressFormat f,int q,FileOutputStream s){check(!s.closed,"compress while open");compresses++;trace.add("compress:"+f+":"+q+":"+s.path);
      if(mode==2||mode==5)throw new IllegalStateException("compress");
      return mode!=3;
   }
 }
'''
java+=new_fill.replace(" fillPhotoSizeWithBytes("," newFill(",1)+"\n"+old_fill.replace(" fillPhotoSizeWithBytes("," oldFill(",1)
# Compression expression/inner closure exact; real surrounding catch and caller verified by source inverse.
java+="static void newCompress(Bitmap resultBitmap,boolean highQuality,String imagePath){try{"+m_new+"}catch(Exception e){FileLog.e(e);}}\n"
java+="static void oldCompress(Bitmap resultBitmap,boolean highQuality,String imagePath){try{"+m_old+"}catch(Exception e){FileLog.e(e);}}\n"
java+=r'''
 static void reset(){opens=closes=reads=logs=compresses=0;trace.clear();currentAccount=-1;}
 static TLRPC.PhotoSize photo(long len,byte[] initial){byte[] b=new byte[20001];new Random(777).nextBytes(b);return new TLRPC.PhotoSize(initial==null?null:initial.clone(),new File(b,len));}
 static List<String> work(){return trace.stream().filter(s->!s.startsWith("close:")).toList();}
 public static void main(String[] args){
   int closed=0;
   for(long len:new long[]{0,1,3,4,19999,20000,20001,Integer.MAX_VALUE,4294967295L})
   for(byte[] initial:new byte[][]{null,new byte[0],new byte[]{1,2}})for(int m=0;m<5;m++){
     mode=m;reset();var a=photo(len,initial);oldFill(a);int oldOpens=opens,oldReads=reads,oldLogs=logs,oldAccount=currentAccount;
     check(closes==0,"historical never closes");
     reset();var b=photo(len,initial);newFill(b);
     check(Arrays.equals(a.bytes,b.bytes),"same exact assigned bytes/partial/size limit "+len+" "+m);
     check(opens==oldOpens&&reads==oldReads&&currentAccount==oldAccount,"same open/read/account route");
     check(closes==opens,"deterministic close");
     check(logs==oldLogs+(m==4&&opens>0&&oldLogs==0?1:0),"same existing error or close failure");
     closed+=closes;
   }
   reset();newFill(null);check(opens==0&&closes==0,"null skips");
   for(boolean high:new boolean[]{false,true})for(int m=0;m<6;m++){
     mode=m;reset();oldCompress(new Bitmap(),high,"edited");var old=work();int o=opens,c=compresses,log=logs;check(closes==0,"historical stream retained");
     reset();newCompress(new Bitmap(),high,"edited");check(opens==o&&compresses==c&&closes==opens,"same invocation and close");
     closed+=closes;
     if(m<4)check(logs==log&&work().equals(old),"format quality path false/error parity");
     else{
       check(logs==1,"close failure reported");
       check(trace.contains(m==4?"log:close:0":"log:compress:1"),"existing catch suppress priority");
     }
   }
   System.out.println("PASS "+checks+" image thumbnail/edited-compression ownership assertions; closed "+closed+" synthetic handles");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"ImageHandleFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"ImageHandleFixture"],check=True)
