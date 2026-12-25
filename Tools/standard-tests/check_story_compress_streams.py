#!/usr/bin/env python3
"""Exact 12 StoryRecorder compression call expressions and helper, LivePlayer try/catch.
Fake streams/bitmaps only: no real images, files, Android device or user data.
Full-source inverse preserves callers' existing catches/finally, paths and handoffs.
"""
from pathlib import Path
import re
import subprocess
import tempfile
import sys

rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder")
root=Path(sys.argv[1])
record=(root/rel/"StoryRecorder.java").read_text()
live=(root/rel/"LivePlayerView.java").read_text()
helper='''    private static void compressBitmapToFile(Bitmap bitmap, Bitmap.CompressFormat format, int quality, File file) throws java.io.IOException {
        try (FileOutputStream stream = new FileOutputStream(file)) {
            bitmap.compress(format, quality, stream);
        }
    }

'''
assert record.count(helper)==1
new_calls=re.compile(r'\bcompressBitmapToFile\((bitmap|maskBitmap|finalBitmap2|finalBitmap), (Bitmap\.CompressFormat\.\w+), ([^,]+), ([\w.]+)\);')
old_calls=re.compile(r'\b(bitmap|maskBitmap|finalBitmap2|finalBitmap)\.compress\((Bitmap\.CompressFormat\.\w+), ([^,]+), new FileOutputStream\(([\w.]+)\)\);')
assert len(new_calls.findall(record))==12
assert not old_calls.search(record)
legacy_record=new_calls.sub(r'\1.compress(\2, \3, new FileOutputStream(\4));',record.replace(helper,""))
assert len(old_calls.findall(legacy_record))==12
assert new_calls.findall(record)==old_calls.findall(legacy_record)
live_old='''                try {
                    bitmap2.compress(Bitmap.CompressFormat.JPEG, 87, new FileOutputStream(thumbFile));'''
live_new='''                try (FileOutputStream stream = new FileOutputStream(thumbFile)) {
                    bitmap2.compress(Bitmap.CompressFormat.JPEG, 87, stream);'''
assert live.count(live_new)==1
legacy_live=live.replace(live_new,live_old)
if len(sys.argv)>2:
    base=Path(sys.argv[2])
    assert legacy_record==(base/rel/"StoryRecorder.java").read_text()
    assert legacy_live==(base/rel/"LivePlayerView.java").read_text()
def live_block(s, anchor):
    a=s.index(anchor);b=s.index("{",a)+1;n=1
    while n:n+=(s[b]=="{")-(s[b]=="}");b+=1
    c=s.index("catch (Exception e)",b);d=s.index("{",c)+1;n=1
    while n:n+=(s[d]=="{")-(s[d]=="}");d+=1
    return s[a:d]
# Exact call arguments in same lexical order; all surrounding caller bytes proven unchanged by inverse.
java=r'''
import java.util.*;
import java.io.IOException;
class CompressFixture {
 static int checks,opens,closes,compresses,logs,mode;
 static List<String> trace=new ArrayList<>();
 static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class File{String path;File(String p){path=p;}}
 static class FileOutputStream implements AutoCloseable {
   File file;boolean closed;
   FileOutputStream(File f)throws IOException{if(mode==3)throw new IOException("open");file=f;opens++;trace.add("open:"+f.path);}
   public void close()throws IOException{check(!closed,"one close");closed=true;closes++;trace.add("close:"+file.path);if(mode==4||mode==5)throw new IOException("close");}
 }
 static class Bitmap {
   enum CompressFormat{JPEG,PNG,WEBP}
   String key;Bitmap(String k){key=k;}
   boolean compress(CompressFormat format,int quality,FileOutputStream stream){
      check(!stream.closed,"stream alive during synchronous compressor");compresses++;
      trace.add("compress:"+key+":"+format+":"+quality+":"+stream.file.path);
      if(mode==2||mode==5)throw new IllegalStateException("compress");
      return mode!=1;
   }
 }
 static class FileLog{static void e(Exception e){logs++;trace.add("log:"+e.getMessage()+":"+e.getSuppressed().length);}}
 static class Entry{File backgroundFile=new File("entry/background");File messageVideoMaskFile=new File("entry/mask");File messageFile=new File("entry/message");}
 static Bitmap bitmap=new Bitmap("bitmap"),maskBitmap=new Bitmap("mask"),finalBitmap2=new Bitmap("final2"),finalBitmap=new Bitmap("final"),bitmap2=new Bitmap("live");
 static File finalFile=new File("final"),file=new File("file"),backgroundFile=new File("background"),messageVideoMaskFile=new File("mask"),paintFile=new File("paint"),finalMessageVideoMaskFile=new File("final-mask"),thumbFile=new File("thumb");
 static Entry outputEntry=new Entry();static boolean forDraft;
'''
java+=helper
for prefix,src,regex in [("candidate",record,new_calls),("historical",legacy_record,old_calls)]:
    calls=[m.group(0) for m in regex.finditer(src)]
    # Exact invocation under synthetic caller catch; full-source inverse checks the real outer semantics untouched.
    java+=f"static void {prefix}(int i) {{ try {{ switch(i) {{\n"
    for i,c in enumerate(calls):java+=f"case {i}: {c} break;\n"
    java+='default:throw new AssertionError();}}catch(Exception e){FileLog.e(e);} }\n'
java+="static void candidateLive(){"+live_block(live,live_new)+"}\n"
java+="static void historicalLive(){"+live_block(legacy_live,live_old)+"}\n"
java+=r'''
 static void invoke(boolean candidate,int i){
   if(i==12){if(candidate)candidateLive();else historicalLive();}
   else if(candidate)candidate(i);else historical(i);
 }
 static void reset(){opens=closes=compresses=logs=0;trace.clear();}
 static List<String> workTrace(){return trace.stream().filter(t->!t.startsWith("close:")).toList();}
 public static void main(String[] args){
   int improved=0;
   for(boolean draft:new boolean[]{false,true}) for(int i=0;i<13;i++)for(int m=0;m<6;m++){
     forDraft=draft;mode=m;reset();invoke(false,i);var old=workTrace();int o=opens,c=compresses,l=logs;
     check(closes==0,"historical FD not closed");reset();invoke(true,i);
     check(opens==o&&compresses==c,"same open/compress count");
     check(closes==opens,"every successful open closed exactly once");
     improved+=closes;
     if(m<=3){check(logs==l&&workTrace().equals(old),"same args, return ignored, logs");}
     else{
       check(logs==1,"close failure routed to catch");
       check(trace.stream().anyMatch(t->t.startsWith("log:"+(mode==4?"close:0":"compress:1"))),"try-with-resource exceptional priority");
       check(trace.stream().filter(t->t.startsWith("open:")||t.startsWith("compress:")).toList().equals(old.stream().filter(t->t.startsWith("open:")||t.startsWith("compress:")).toList()),"same args even close failure");
     }
   }
   System.out.println("PASS "+checks+" exact compressor call/stream ownership assertions; closed "+improved+" synthetic handles");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"CompressFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"CompressFixture"],check=True)
