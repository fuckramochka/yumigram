import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;
final class Bench {
 static long checks;static volatile int sink;
 static void shortCheck(int n){
   int[] a={-91,555,666},b=a.clone(),c=a.clone();
   String expected=NumberOracle.formatShortNumber(n,a),fast=NumberFast.formatShortNumber(n,b),rust=NumberNative.shortNumber(n,c);
   if(!expected.equals(fast)||!expected.equals(rust)||!Arrays.equals(a,b)||!Arrays.equals(a,c))throw new AssertionError("short "+n+" exp="+expected+" "+Arrays.toString(a)+" java="+fast+" "+Arrays.toString(b)+" rust="+rust+" "+Arrays.toString(c));
   checks+=4;
   if(!expected.equals(NumberOracle.formatShortNumber(n,null))||!expected.equals(NumberFast.formatShortNumber(n,null))||!expected.equals(NumberNative.shortNumber(n,null)))throw new AssertionError("null rounded "+n);
   checks+=3;
 }
 static void wholeCheck(int v,int d){String a=NumberOracle.formatWholeNumber(v,d),b=NumberFast.formatWholeNumber(v,d);if(!a.equals(b))throw new AssertionError("whole "+v+" "+d+" expected="+a+" actual="+b);checks++;}
 static void parity(){
   for(int n=-10000;n<=1000000;n++)shortCheck(n);
   System.out.println("all counters -10000..1000000 passed; assertions="+checks);
   Random r=new Random(278154);for(int i=0;i<200000;i++){int n=r.nextInt(),d=r.nextInt();shortCheck(n);wholeCheck(n,d);wholeCheck(n,0);wholeCheck(n,1000);wholeCheck(n%10000000,d%10000000);}
   int[] edges={Integer.MIN_VALUE,Integer.MIN_VALUE+1,-1000000000,-1001,-1000,-999,-1,0,1,9,99,100,999,1000,1001,1099,1100,1199,1999,999999,1000000,1000001,1099999,1100000,999999999,1000000000,1000000001,1999999999,Integer.MAX_VALUE-1,Integer.MAX_VALUE};
   Locale old=Locale.getDefault();try{for(Locale l:new Locale[]{Locale.ROOT,Locale.US,Locale.GERMANY,Locale.forLanguageTag("ar-EG"),Locale.forLanguageTag("fa-IR"),Locale.forLanguageTag("tr-TR"),Locale.forLanguageTag("th-TH")}){
       Locale.setDefault(l);for(int v:edges){shortCheck(v);for(int d:edges)wholeCheck(v,d);}
   }}finally{Locale.setDefault(old);}
   // Public suffix array may be edited by a plugin; retain live element reads,
   // including null and arbitrary literal text, without interpreting formats.
   String[] suffix={null,"K%","𝕄",null,"+",""};System.arraycopy(suffix,0,NumberOracle.numbersSignatureArray,0,suffix.length);System.arraycopy(suffix,0,NumberFast.numbersSignatureArray,0,suffix.length);
   for(int v:edges)for(int d:edges)wholeCheck(v,d);
   for(int n:edges){boolean a=false,b=false;try{NumberOracle.formatShortNumber(n,new int[0]);}catch(ArrayIndexOutOfBoundsException e){a=true;}try{NumberFast.formatShortNumber(n,new int[0]);}catch(ArrayIndexOutOfBoundsException e){b=true;}if(!a||!b)throw new AssertionError("empty rounded array behavior");checks++;}
 }
 record Case(int n,int dif,boolean rounded){}
 static Case[][] corpus(int n){Random r=new Random(51+n);Case[][] a=new Case[8][n];for(int j=0;j<8;j++)for(int i=0;i<n;i++){
   int kind=r.nextInt(5),v=switch(kind){case 0->r.nextInt(1000);case 1->r.nextInt(100000);case 2->r.nextInt(1000000)*1000;case 3->r.nextInt(Integer.MAX_VALUE);default->r.nextInt(10000000);};int d=r.nextBoolean()?0:1000; a[j][i]=new Case(v,d,r.nextBoolean());
 }return a;}
 static String[] run(int mode,Case[] input,boolean whole){String[] out=new String[input.length];int[] rounded={0};for(int i=0;i<input.length;i++){
   Case c=input[i];int[] rd=c.rounded?rounded:null;
   out[i]=whole?(mode==0?NumberOracle.formatWholeNumber(c.n,c.dif):NumberFast.formatWholeNumber(c.n,c.dif)):
      switch(mode){case 0->NumberOracle.formatShortNumber(c.n,rd);case 1->NumberFast.formatShortNumber(c.n,rd);case 2->NumberNative.shortNumber(c.n,rd);default->throw new AssertionError();};
 }sink+=rounded[0];return out;}
 static long allocated(){return ((com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(Thread.currentThread().threadId());}
 static double percentile(long[] a,double p,int n){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1]/1000.0/n;}
 static void benchmark(int rows,int rounds,boolean whole){benchmark(rows,rounds,whole,false);}
 static void benchmark(int rows,int rounds,boolean whole,boolean integerOnly){Case[][] c=corpus(rows);
   if(integerOnly){Random exact=new Random(818);for(int j=0;j<c.length;j++)for(int i=0;i<c[j].length;i++)c[j][i]=new Case((1+exact.nextInt(100000))*1000,1000,false);}
   Random rnd=new Random(rows);int modes=whole?2:3;
   for(int i=0;i<100;i++)for(int m=0;m<modes;m++)sink+=run(m,c[i%8],whole).length;
   long[][] ns=new long[modes][rounds],bytes=new long[modes][rounds];for(int i=0;i<rounds;i++){
     Case[] input=c[rnd.nextInt(8)];int shift=rnd.nextInt(modes);for(int j=0;j<modes;j++){int m=(j+shift)%modes;long b=allocated(),t=System.nanoTime();String[] out=run(m,input,whole);ns[m][i]=System.nanoTime()-t;bytes[m][i]=allocated()-b;sink+=out[rows-1].length();}
   }
   String[] names={"original","java_direct","rust_JNI"};for(int m=0;m<modes;m++){Arrays.sort(bytes[m]);System.out.printf(Locale.ROOT,"path=%s rows=%d mode=%s median_us_per_label=%.3f p95_us_per_label=%.3f JVM_bytes_per_label=%.1f%n",whole?(integerOnly?"whole_integer":"whole_mixed"):"short",rows,names[m],percentile(ns[m],.5,rows),percentile(ns[m],.95,rows),(double)bytes[m][rounds/2]/rows);}
 }
 public static void main(String[] args){System.load(Path.of("libnumber.so").toAbsolutePath().toString());String[] old=NumberOracle.numbersSignatureArray.clone();parity();System.arraycopy(old,0,NumberOracle.numbersSignatureArray,0,old.length);System.arraycopy(old,0,NumberFast.numbersSignatureArray,0,old.length);if(Arrays.asList(args).contains("--bench")){benchmark(20,800,false);benchmark(1000,400,false);benchmark(1000,400,true);benchmark(1000,400,true,true);}System.out.println("TOTAL exact assertions="+checks+" sink="+sink);}
}
