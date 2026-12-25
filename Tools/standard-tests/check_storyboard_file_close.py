#!/usr/bin/env python3
"""Exact storyboard parser, synthetic file lines and instrumented file handle.
No user files, media, network or Android device used.
"""
from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Components/VideoSeekPreviewImage.java")
source=(Path(sys.argv[1])/rel).read_text()
new='''        try (RandomAccessFile ram = new RandomAccessFile(file, "r")) {
            long picId = 0;'''
old='''        try {
            RandomAccessFile ram = new RandomAccessFile(file, "r");

            long picId = 0;'''
assert source.count(new)==1
legacy=source.replace(new,old)
if len(sys.argv)>2:
    assert legacy==(Path(sys.argv[2])/rel).read_text(),'non-parser edit detected'
def method(s):
    a=s.index("public void parseStoryBoardMap(File file)")
    b=s.index("{",a)+1; n=1
    while n:
        n+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
java=r'''
import java.util.*;
class StoryMapFixture {
 static int opens,closes,logs,checks;
 static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 static class File {String[] lines;int failAt;boolean missing,closeFails;
    File(String[] lines,int failAt,boolean missing,boolean closeFails){this.lines=lines;this.failAt=failAt;this.missing=missing;this.closeFails=closeFails;}
 }
 static class RandomAccessFile implements AutoCloseable {
    File file;int index;boolean closed;
    RandomAccessFile(File f,String mode) throws Exception{if(f.missing)throw new Exception("missing");check(mode.equals("r"),"read only");file=f;opens++;}
    String readLine() throws Exception{check(!closed,"read before close");if(index==file.failAt)throw new Exception("read failure");return index<file.lines.length?file.lines[index++]:null;}
    public void close() throws Exception{check(!closed,"close exactly once");closed=true;closes++;if(file.closeFails)throw new Exception("close failure");}
 }
 static class FileLog {static void e(Exception e){logs++;}}
 static class StoryBoardFrame {double pts;int left,top;StoryBoardFrame(double p,int l,int t){pts=p;left=l;top=t;}}
 long storyBoardPictureDocId; int storyBoardFrameWidth,storyBoardFrameHeight; ArrayList<StoryBoardFrame> storyBoardMap;
 String result(){StringBuilder b=new StringBuilder();b.append(storyBoardPictureDocId).append(':').append(storyBoardFrameWidth).append(':').append(storyBoardFrameHeight);
   if(storyBoardMap==null)return b+":null";for(StoryBoardFrame f:storyBoardMap)b.append(':').append(f.pts).append(',').append(f.left).append(',').append(f.top);return b.toString();}
'''
java+=method(source)+"\n"+method(legacy).replace("parseStoryBoardMap(","parseLegacy(",1)
java+=r'''
 static void compare(File f,String why){
    StoryMapFixture a=new StoryMapFixture(),b=new StoryMapFixture();int before=opens,cb=closes,lb=logs;
    a.parseLegacy(f);int priorOpens=opens-before,priorLogs=logs-lb;check(closes==cb,"baseline leak "+why);
    before=opens;lb=logs;b.parseStoryBoardMap(f);check(opens-before==priorOpens,"one handle per same input "+why);
    check(closes-cb==priorOpens,"close each opened handle exactly once "+why);
    check(logs-lb==priorLogs,"parse log parity "+why);check(a.result().equals(b.result()),"parsed output parity "+why);
 }
 public static void main(String[] args){
  String[] valid={"file=mtproto:123","frame_width=160","frame_height=100","3,30,40","1,10,20","2,20,30","1,11,21","ignored"};
  compare(null,"null");compare(new File(valid,-1,true,false),"missing");
  compare(new File(valid,-1,false,false),"valid and sorted");compare(new File(new String[0],-1,false,false),"empty");
  for(int i=0;i<=valid.length;i++)compare(new File(valid,i,false,false),"read exception at "+i);
  for(String bad:new String[]{"frame_width=no","frame_height=bad","file=mtproto:bad","bad,3,4","3,bad,4","3,4,bad"}){
    String[] copy=valid.clone();copy[4]=bad;compare(new File(copy,-1,false,false),"malformed "+bad);
  }
  var ok=new StoryMapFixture();ok.parseStoryBoardMap(new File(valid,-1,false,false));
  check(ok.storyBoardMap.get(0).left==10&&ok.storyBoardMap.get(1).left==11&&ok.storyBoardMap.get(3).pts==3,"sorted stable equal PTS");
  int cb=closes,lb=logs;ok.parseStoryBoardMap(new File(valid,-1,false,true));check(closes==cb+1&&logs==lb+1&&ok.storyBoardMap==null,"close failure logged fail closed");
  System.out.println("PASS "+checks+" exact parser/closure/exception assertions, closes="+closes);
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"StoryMapFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"StoryMapFixture"],check=True)
