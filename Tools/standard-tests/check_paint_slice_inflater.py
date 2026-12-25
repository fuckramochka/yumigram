#!/usr/bin/env python3
"""Exact Slice store/get and Painting restore methods; synthetic file handles and real host zlib bytes.
No actual media, temp slice files, GPU or device. Historical EOF spin bounded by fake read cap.
"""
from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Components/Paint")
root=Path(sys.argv[1])
src=(root/rel/"Slice.java").read_text()
painting=(root/rel/"Painting.java").read_text()
def block(s,sig):
    a=s.index(sig); b=s.index("{",a)+1; n=1
    while n:n+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
old_store=r'''    private void storeData(ByteBuffer data) {
        try {
            final byte[] input = data.array();
            FileOutputStream fos = new FileOutputStream(file);

            final Deflater deflater = new Deflater(Deflater.BEST_SPEED, true);
            deflater.setInput(input, data.arrayOffset(), data.remaining());
            deflater.finish();

            byte[] buf = new byte[1024];
            while (!deflater.finished()) {
                int byteCount = deflater.deflate(buf);
                fos.write(buf, 0, byteCount);
            }
            deflater.end();

            fos.close();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }'''
old_get=r'''    public ByteBuffer getData() {
        try {
            byte[] input = new byte[1024];
            byte[] output = new byte[1024];
            FileInputStream fin = new FileInputStream(file);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            Inflater inflater = new Inflater(true);

            while (true) {
                int numRead = fin.read(input);
                if (numRead != -1) {
                    inflater.setInput(input, 0, numRead);
                }

                int numDecompressed;
                while ((numDecompressed = inflater.inflate(output, 0, output.length)) != 0) {
                    bos.write(output, 0, numDecompressed);
                }

                if (inflater.finished()) {
                    break;
                } else if (inflater.needsInput()) {
                    continue;
                }
            }

            inflater.end();
            ByteBuffer result = ByteBuffer.wrap(bos.toByteArray(), 0, bos.size());

            bos.close();
            fin.close();

            return result;
        } catch (Exception e) {
            FileLog.e(e);
        }

        return null;
    }'''
old_restore=r'''    private void restoreSliceInternal(final Slice slice, boolean forget) {
        if (slice == null) {
            return;
        }

        ByteBuffer buffer = slice.getData();

        int tex = getTexture();
        if (slice.getTexture() == 1 && bitmapBlurTexture != null) {
            tex = bitmapBlurTexture.texture();
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex);
        GLES20.glTexSubImage2D(GLES20.GL_TEXTURE_2D, 0, slice.getX(), slice.getY(), slice.getWidth(), slice.getHeight(), GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer);
        if (!isSuppressingChanges() && delegate != null) {
            delegate.contentChanged();
        }

        if (forget) {
            slice.cleanResources();
        }
    }'''
new_store=block(src,"    private void storeData(")
new_get=block(src,"    public ByteBuffer getData(")
new_restore=block(painting,"    private void restoreSliceInternal(")
assert "throw new EOFException" in new_get and "getBytesRead()" in new_get
assert new_restore.replace("        if (buffer == null) {\n            return;\n        }\n","")==old_restore
legacy=src.replace(new_store,old_store).replace(new_get,old_get)
for imp in ("import java.io.EOFException;","import java.io.IOException;","import java.util.zip.DataFormatException;"):
    legacy=legacy.replace(imp+"\n","")
if len(sys.argv)>2:
    base=Path(sys.argv[2])
    assert legacy==(base/rel/"Slice.java").read_text()
    assert painting.replace(new_restore,old_restore)==(base/rel/"Painting.java").read_text()
java=r'''
import java.util.*;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
class SliceFixture {
 static int checks,opens,closes,ends,reads,logs,baosCloses,uploads,content,clean;
 static int mode,chunk=1024,readLimit=100000;
 static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static void reset(){opens=closes=ends=reads=logs=baosCloses=uploads=content=clean=0;mode=0;chunk=1024;readLimit=100000;}
 static class File {byte[] bytes=new byte[0];boolean missing;}
 static class FileOutputStream implements AutoCloseable{
   File file;boolean closed;
   FileOutputStream(File f)throws IOException{if(mode==1)throw new IOException("open");file=f;file.bytes=new byte[0];opens++;}
   void write(byte[] b,int o,int n)throws IOException{check(!closed,"output open");if(mode==2)throw new IOException("write");int prior=file.bytes.length;file.bytes=Arrays.copyOf(file.bytes,prior+n);System.arraycopy(b,o,file.bytes,prior,n);}
   public void close()throws IOException{check(!closed,"one output close");closed=true;closes++;if(mode==3)throw new IOException("close");}
 }
 static class FileInputStream implements AutoCloseable{
   File file;int pos;boolean closed;
   FileInputStream(File f)throws IOException{if(f==null||f.missing||mode==1)throw new IOException("missing");file=f;opens++;}
   int read(byte[] b)throws IOException{check(!closed,"input open");reads++;if(reads>readLimit)throw new IOException("bounded historical spin");
     if(mode==2)throw new IOException("read");if(mode==4)return 0;if(pos>=file.bytes.length)return -1;
     int n=Math.min(chunk,Math.min(b.length,file.bytes.length-pos));System.arraycopy(file.bytes,pos,b,0,n);pos+=n;return n;}
   public void close()throws IOException{check(!closed,"one input close");closed=true;closes++;if(mode==3)throw new IOException("close");}
 }
 static class ByteArrayOutputStream extends java.io.ByteArrayOutputStream{
   boolean closed;
   @Override public void close()throws IOException{check(!closed,"one output memory close");closed=true;baosCloses++;}
 }
 static class Deflater {
   static final int BEST_SPEED=java.util.zip.Deflater.BEST_SPEED;
   final java.util.zip.Deflater impl;boolean ended;
   Deflater(int level,boolean nowrap){check(level==BEST_SPEED&&nowrap,"raw BEST_SPEED");impl=new java.util.zip.Deflater(level,nowrap);}
   void setInput(byte[] b,int o,int n){impl.setInput(b,o,n);}
   void finish(){impl.finish();}
   boolean finished(){return impl.finished();}
   int deflate(byte[] b){return impl.deflate(b);}
   void end(){check(!ended,"one deflater end");ended=true;impl.end();ends++;}
 }
 static class Inflater {
   final java.util.zip.Inflater impl;boolean ended,input;
   Inflater(boolean nowrap){check(nowrap,"raw inflate");impl=new java.util.zip.Inflater(nowrap);}
   boolean finished(){return mode==5||mode==6?false:impl.finished();}
   boolean needsInput(){return mode==5||mode==6?!input:impl.needsInput();}
   boolean needsDictionary(){return mode==5&&input;}
   long getBytesRead(){return mode==5||mode==6?0:impl.getBytesRead();}
   void setInput(byte[] b,int o,int n){input=true;impl.setInput(b,o,n);}
   int inflate(byte[] b,int o,int n)throws DataFormatException{return mode==5||mode==6?0:impl.inflate(b,o,n);}
   void end(){check(!ended,"one inflater end");ended=true;impl.end();ends++;}
 }
 static class FileLog{static void e(Exception e){logs++;}}
 static class Slice {
   ByteBuffer data;Slice(ByteBuffer b){data=b;}ByteBuffer getData(){return data;}
   int getTexture(){return 1;}int getX(){return 2;}int getY(){return 3;}int getWidth(){return 4;}int getHeight(){return 5;}
   void cleanResources(){clean++;}
 }
 static class Texture{int texture(){return 9;}}
 static class Delegate{void contentChanged(){content++;}}
 static class GLES20{
   static final int GL_TEXTURE_2D=1,GL_RGBA=2,GL_UNSIGNED_BYTE=3;static int bound;
   static void glBindTexture(int target,int tex){bound=tex;}
   static void glTexSubImage2D(int target,int level,int x,int y,int w,int h,int format,int type,ByteBuffer b){uploads++;}
 }
'''
common='''File file=new File();Texture bitmapBlurTexture=new Texture();Delegate delegate=new Delegate();
boolean suppress;boolean isSuppressingChanges(){return suppress;}int getTexture(){return 8;}'''
java+="static class Old{"+common+old_store+old_get+old_restore+"}\n"
java+="static class New{"+common+new_store+new_get+new_restore+"}\n"
java+=r'''
 static byte[] bytes(ByteBuffer b){if(b==null)return null;byte[] q=new byte[b.remaining()];b.duplicate().get(q);return q;}
 static void failure(New n,byte[] encoded,int m,String why){
   reset();n.file.bytes=encoded;mode=m;var b=n.getData();
   check(b==null&&logs==1,"fail closed "+why);
   check(closes==opens,"input stream closed "+why);
   check(ends==opens,"inflater ended "+why);
   check(reads<4000,"bounded failure "+why);
 }
 public static void main(String[] args){
   Random r=new Random(12345);int valid=0;
   for(int size:new int[]{0,1,2,8,100,1023,1024,1025,2048,4097,10000,33000})for(int kind=0;kind<3;kind++)for(int offset:new int[]{0,3})for(int part:new int[]{0,1}){
     byte[] raw=new byte[size+offset+3];
     if(kind==0)r.nextBytes(raw);else if(kind==1)Arrays.fill(raw,(byte)7);else for(int i=0;i<raw.length;i++)raw[i]=(byte)(i%17);
     ByteBuffer data=ByteBuffer.wrap(raw);data.position(offset);data.limit(offset+size);
     if(part==1)data=data.slice();
     Old a=new Old();New b=new New();
     reset();a.storeData(data.duplicate());check(logs==0&&opens==1&&closes==1&&ends==1,"baseline store");
     reset();b.storeData(data.duplicate());check(logs==0&&opens==1&&closes==1&&ends==1,"candidate store");
     check(Arrays.equals(a.file.bytes,b.file.bytes),"identical raw encoded bytes");
     for(int split:new int[]{1,7,1024}){
       reset();chunk=split;byte[] expected=bytes(a.getData());check(expected!=null&&logs==0,"baseline valid");
       reset();chunk=split;byte[] actual=bytes(b.getData());check(actual!=null&&Arrays.equals(expected,actual),"valid exact decode "+size+" "+kind+" "+offset+" "+part+" "+split);
       check(opens==1&&closes==1&&ends==1&&baosCloses==1,"valid deterministic cleanup");valid++;
     }
   }
   New b=new New();Old a=new Old();byte[] raw=new byte[10000];r.nextBytes(raw);reset();b.storeData(ByteBuffer.wrap(raw));byte[] encoded=b.file.bytes.clone();
   // Historical getData repeatedly reads EOF; fake cap bounds this test instead of hanging a real render queue.
   reset();readLimit=4000;a.file.bytes=Arrays.copyOf(encoded,encoded.length-1);check(a.getData()==null&&reads==4001&&opens==1&&closes==0&&ends==0,"historical truncated EOF spin + cleanup missing");
   for(int end:new int[]{0,1,10,encoded.length/2,encoded.length-1})failure(b,Arrays.copyOf(encoded,end),0,"truncated "+end);
   failure(b,new byte[]{(byte)0xff,(byte)0xff,(byte)0xff},0,"corrupt reserved block");
   failure(b,encoded,2,"read exception");failure(b,encoded,3,"close exception");failure(b,encoded,4,"zero read");
   failure(b,encoded,5,"synthetic dictionary");failure(b,encoded,6,"synthetic inflater no progress");
   reset();b.file.missing=true;check(b.getData()==null&&opens==0&&closes==0&&ends==0&&logs==1,"missing no resource");b.file.missing=false;
   for(int err:new int[]{1,2,3}){reset();mode=err;b.storeData(ByteBuffer.wrap(raw));check(logs==1&&opens==closes&&ends==opens,"output cleanup exception "+err);}
   reset();b.storeData(ByteBuffer.allocateDirect(20));check(logs==1&&opens==0&&ends==0,"direct data legacy failure no allocations");
   // Exact caller invalid data guard: no GL upload/contentChanged or new failed-file deletion.
   for(boolean forget:new boolean[]{false,true})for(boolean suppressed:new boolean[]{false,true}){
     reset();b.suppress=suppressed;b.restoreSliceInternal(new Slice(null),forget);check(uploads==0&&content==0&&clean==0,"failed data no GL/content/delete");
     b.restoreSliceInternal(null,forget);check(uploads==0,"null slice no GL");
     b.restoreSliceInternal(new Slice(ByteBuffer.wrap(raw)),forget);check(uploads==1&&content==(suppressed?0:1)&&clean==(forget?1:0)&&GLES20.bound==9,"valid restore unchanged");
   }
   System.out.println("PASS "+checks+" exact slice/restore assertions, "+valid+" valid raw byte parity cases; baseline EOF spin bounded at 4001 reads");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"SliceFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"SliceFixture"],check=True)
