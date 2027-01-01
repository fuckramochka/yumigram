import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;
final class Bench {
 static long checks;static volatile int sink;
 static String oracle(int mode,int p,int d,int flags){boolean l=(flags&1)!=0,n=(flags&2)!=0;return switch(mode){
   case 0->DurationOracle.formatDuration(p,l,n);case 1->DurationOracle.formatTimestamp(p);case 2->DurationOracle.formatFullDuration(p);case 3->DurationOracle.formatDurationNoHours(p,l);case 4->DurationOracle.formatDuration(p,d,l);case 5->DurationOracle.formatVideoDuration(p,d);case 6->DurationOracle.formatCount(p);default->throw new AssertionError();};}
 static String fast(int mode,int p,int d,int flags){boolean l=(flags&1)!=0,n=(flags&2)!=0;return switch(mode){
   case 0->DurationFast.formatDuration(p,l,n);case 1->DurationFast.formatTimestamp(p);case 2->DurationFast.formatFullDuration(p);case 3->DurationFast.formatDurationNoHours(p,l);case 4->DurationFast.formatDuration(p,d,l);case 5->DurationFast.formatVideoDuration(p,d);case 6->DurationFast.formatCount(p);default->throw new AssertionError();};}
 static void check(int mode,int p,int d,int f){String expected=oracle(mode,p,d,f),actual=fast(mode,p,d,f),rust=DurationNative.format(mode,p,d,f);
   if(!expected.equals(actual)||!expected.equals(rust))throw new AssertionError("mode="+mode+" p="+p+" d="+d+" flags="+f+" expected="+expected+" actual="+actual+" rust="+rust);checks+=2;}
 static void singles(int d){for(int f=0;f<4;f++)check(0,d,0,f);check(1,d,0,0);check(2,d,0,0);check(3,d,0,0);check(3,d,0,1);check(6,d,0,0);}
 static void pairs(int p,int d){check(4,p,d,0);check(4,p,d,1);check(5,p,d,0);}
 static void parity(){
   // Exhaust second/minute/hour boundaries including the original peculiar
   // negative remainder and %-width behavior, no semantic cleanup.
   for(int d=-100000;d<=100000;d++)singles(d);
   System.out.println("all seconds -100000..100000 passed, assertions="+checks);
   for(int c=0;c<=1000000;c++)check(6,c,0,0);
   Random r=new Random(15039);for(int i=0;i<100000;i++){int p=r.nextInt(),d=r.nextInt();singles(d);pairs(p,d);pairs(p%7201,d%7201);}
   int[] edges={Integer.MIN_VALUE,Integer.MIN_VALUE+1,-1000000000,-3601,-3600,-3599,-601,-600,-599,-61,-60,-59,-10,-9,-1,0,1,9,10,59,60,61,599,600,601,3599,3600,3601,7200,86399,86400,999,1000,1001,999999,1000000,Integer.MAX_VALUE-1,Integer.MAX_VALUE};
   Locale original=Locale.getDefault();try{
     for(Locale l:new Locale[]{Locale.US,Locale.ROOT,Locale.GERMANY,Locale.forLanguageTag("ar-EG"),Locale.forLanguageTag("fa-IR"),Locale.forLanguageTag("tr-TR"),Locale.forLanguageTag("th-TH")} ){
       Locale.setDefault(l);for(int p:edges){singles(p);for(int d:edges)pairs(p,d);}
     }
   }finally{Locale.setDefault(original);}
   for(int d:edges){if(!DurationOracle.formatShortDuration(d).equals(DurationFast.formatShortDuration(d))||!DurationOracle.formatLongDuration(d).equals(DurationFast.formatLongDuration(d))||!DurationOracle.formatDuration(d,true).equals(DurationFast.formatDuration(d,true)))throw new AssertionError("wrapper");checks+=3;}
   for(int p:edges)for(int d:edges){if(!DurationOracle.formatShortDuration(p,d).equals(DurationFast.formatShortDuration(p,d))||!DurationOracle.formatLongDuration(p,d).equals(DurationFast.formatLongDuration(p,d)))throw new AssertionError("pair wrapper");checks+=2;}
 }
 record Case(int mode,int p,int d,int f){}
 static Case[][] corpus(int n){Random r=new Random(76+n);Case[][] result=new Case[8][n];for(int j=0;j<8;j++)for(int i=0;i<n;i++){
   int mode=r.nextInt(7),p=r.nextInt(10800),d=r.nextInt(21600),f=r.nextInt(4);if(r.nextInt(12)==0)d=0;if(r.nextInt(20)==0)p=-p;if(mode==6)p=r.nextInt(Integer.MAX_VALUE);result[j][i]=new Case(mode,p,d,f);
 }return result;}
 static String[] run(int m,Case[] input){String[] out=new String[input.length];for(int i=0;i<input.length;i++){Case c=input[i];out[i]=switch(m){case 0->oracle(c.mode,c.p,c.d,c.f);case 1->fast(c.mode,c.p,c.d,c.f);case 2->DurationNative.format(c.mode,c.p,c.d,c.f);default->throw new AssertionError();};}return out;}
 static long allocated(){return ((com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(Thread.currentThread().threadId());}
 static double percentile(long[] a,double p,int n){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1]/1000.0/n;}
 static void bench(int rows,int rounds){Case[][] c=corpus(rows);Random rnd=new Random(rows);for(int i=0;i<100;i++)for(int m=0;m<3;m++)sink+=run(m,c[i%8]).length;
  long[][] ns=new long[3][rounds],bytes=new long[3][rounds];for(int i=0;i<rounds;i++){Case[] input=c[rnd.nextInt(8)];int shift=rnd.nextInt(3);for(int j=0;j<3;j++){int m=(j+shift)%3;long b=allocated(),t=System.nanoTime();String[] out=run(m,input);ns[m][i]=System.nanoTime()-t;bytes[m][i]=allocated()-b;sink+=out[rows-1].length();}}
  String[] names={"exact_Formatter","java_ASCII_builder","rust_JNI"};for(int m=0;m<3;m++){Arrays.sort(bytes[m]);System.out.printf(Locale.ROOT,"rows=%d mode=%s median_us_per_label=%.3f p95_us_per_label=%.3f JVM_bytes_per_label=%.1f%n",rows,names[m],percentile(ns[m],.5,rows),percentile(ns[m],.95,rows),(double)bytes[m][rounds/2]/rows);}
 }
 public static void main(String[] args){System.load(Path.of("libduration.so").toAbsolutePath().toString());parity();if(Arrays.asList(args).contains("--bench")){bench(20,800);bench(1000,400);}System.out.println("TOTAL exact assertions="+checks+" sink="+sink);}
}
