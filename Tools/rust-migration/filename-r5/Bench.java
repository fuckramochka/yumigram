import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;
final class Bench {
 static long checks;static volatile int sink;
 static void compare(String in,boolean nativeCheck){
   String expected=FilenameOracle.fixFileName(in),java=FilenameFast.fixFileName(in),pattern=FilenamePattern.fixFileName(in);
   if(!Objects.equals(expected,java)||!Objects.equals(expected,pattern))throw new AssertionError("mismatch code units "+hex(in)+" expected="+hex(expected)+" got="+hex(java));
   if((expected==in)!=(java==in)||(expected==in)!=(pattern==in))throw new AssertionError("unchanged identity mismatch "+hex(in));
   checks+=4;
   if(nativeCheck){String r=FilenameNative.fixFileName(in);if(!Objects.equals(expected,r))throw new AssertionError("native mismatch "+hex(in));checks++;}
 }
 static String hex(String s){if(s==null)return "null";StringBuilder b=new StringBuilder();for(int i=0;i<s.length();i++)b.append(String.format("\\u%04x",(int)s.charAt(i)));return b.toString();}
 static void parity(){
   String[] edges={null,"",new String("")," ","\u0000", "   ","a",new String("plain.mp4"),"../a", "..\\a", "C:\\a:b\"*?<>|", "../..//", "./", "..", "...", "CON", "AUX", " . ","a\u0000b", "\u0000a\u0000", "\u202Ea.pdf", "a\u202Db", "\u202Cb", "\u202Eb\u202E", "\u0001\u001f\u007f", "\t hello \n", "\u00A0a\u00A0", "\u2000a\u2000", "a\uD800b", "a\uDC00b", "😀.png", "abc\u202E.\u0001txt", "\u0000\\ x \u0000"};
   for(String s:edges)compare(s,true);
   for(int c=0;c<=0xffff;c++){
     String one=String.valueOf((char)c);
     compare(one,true);compare("A"+one+"B",true);compare(one+"abc",true);compare("abc"+one,true);
     compare(" \u0000"+one+"\\"+one+" \u0000",true);
   }
   System.out.println("all BMP positions passed, assertions="+checks);
   for(int cp=0x10000;cp<=0x10ffff;cp++){
     String s=new String(Character.toChars(cp));
     compare("A"+s+"B",true);compare(" \u0001"+s+"\u202E ",true);
   }
   System.out.println("all Unicode supplementary scalar values passed, assertions="+checks);
   Random random=new Random(70319);char[] hotspots={0,1,31,32,127,'<','>',':','"','/','\\','|','?','*',0x202e,0x202d,0x202c,0xD800,0xDC00};
   for(int i=0;i<50000;i++){
     int n=random.nextInt(170);StringBuilder s=new StringBuilder(n);
     for(int j=0;j<n;j++)s.append(random.nextBoolean()?hotspots[random.nextInt(hotspots.length)]:(char)random.nextInt(65536));
     compare(s.toString(),true);
   }
   String longInput="a\\\u202E\u0000😀\u001f".repeat(5000)+" ";compare(longInput,true);
 }
 static String[][] corpora(int n){
   String[] allowed={"sample-episode-", "picture_", "Документ-", "Звіт-", "résumé_", "画像-", "เพลง-", "ascii filename ", "file 123-", "archive_", "🎬-"};
   String[] bad={"\\foo:", "a\u202Eb", " \u0001z ", "x?y<z>", "file|name", "a/b", "\u007f", " trailing ", "\u0000x"};
   String[] ext={".pdf",".txt",".zip",".mp4",".ogg",".jpg",".webp",".apk",".dat",""};
   Random r=new Random(51+n);String[][] result=new String[8][n];
   for(int j=0;j<8;j++)for(int i=0;i<n;i++){
       String name=allowed[r.nextInt(allowed.length)]+r.nextInt(10000000)+ext[r.nextInt(ext.length)];
       if(r.nextInt(100)<17){String part=bad[r.nextInt(bad.length)];name=r.nextBoolean()?part+name:name+part;}
       result[j][i]=name;
   }return result;
 }
 static String[] run(int mode,String[] input){
   String[] output=new String[input.length];for(int i=0;i<input.length;i++)output[i]=switch(mode){
     case 0->FilenameOracle.fixFileName(input[i]);case 1->FilenamePattern.fixFileName(input[i]);case 2->FilenameFast.fixFileName(input[i]);case 3->FilenameNative.fixFileName(input[i]);default->throw new AssertionError();};return output;
 }
 static long allocated(){return ((com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(Thread.currentThread().threadId());}
 static double percentile(long[] a,double p,int n){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1]/1000.0/n;}
 static void benchmark(int rows,int rounds){
   String[][] corp=corpora(rows);Random random=new Random(rows);
   for(int i=0;i<100;i++)for(int m=0;m<4;m++)sink+=run(m,corp[i%8]).length;
   long[][] ns=new long[4][rounds],bytes=new long[4][rounds];
   for(int i=0;i<rounds;i++){
     String[] input=corp[random.nextInt(8)];int shift=random.nextInt(4);
     for(int j=0;j<4;j++){
       int m=(j+shift)%4;long b=allocated(),t=System.nanoTime();String[] out=run(m,input);ns[m][i]=System.nanoTime()-t;bytes[m][i]=allocated()-b;sink+=out[rows-1].length();
     }
   }
   String[] names={"exact_regex","precompiled_pattern","java_direct_scan","rust_JNI"};
   for(int m=0;m<4;m++){
       Arrays.sort(bytes[m]);System.out.printf(Locale.ROOT,"rows=%d mode=%s median_us_per_row=%.3f p95_us_per_row=%.3f allocated_bytes_per_row=%.1f%n",rows,names[m],percentile(ns[m],.5,rows),percentile(ns[m],.95,rows),((double)bytes[m][rounds/2])/rows);
   }
 }
 public static void main(String[] args){System.load(Path.of("libfilename.so").toAbsolutePath().toString());parity();if(Arrays.asList(args).contains("--bench")){benchmark(20,800);benchmark(1000,350);}System.out.println("TOTAL exact assertions="+checks+" sink="+sink);}
}
