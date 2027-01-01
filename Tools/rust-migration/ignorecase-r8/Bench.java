import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;
final class Bench {
 static long checks;static volatile long sink;
 static int call(int mode,String a,String b){return switch(mode){case 0->IndexOracle.indexOfIgnoreCase(a,b);case 1->IndexFast.first(a,b);case 2->IndexFast.asciiFirst(a,b);case 3->IndexFast.bounded(a,b);case 4->IndexFast.nativeFull(a,b);case 5->IndexProduction.indexOfIgnoreCase(a,b);default->throw new AssertionError();};}
 static void check(String a,String b){int expected=call(0,a,b);for(int m=1;m<6;m++){int actual=call(m,a,b);if(expected!=actual)throw new AssertionError("mode="+m+" expected="+expected+" actual="+actual+" lengths="+a.length()+","+b.length());checks++;}}
 static void nulls(){for(String a:new String[]{null,"","x"})for(String b:new String[]{null,"","x"}){if(a!=null&&b!=null){check(a,b);continue;}Class<?> expected=null;try{call(0,a,b);}catch(Throwable e){expected=e.getClass();}for(int m=1;m<6;m++){Class<?> actual=null;try{call(m,a,b);}catch(Throwable e){actual=e.getClass();}if(expected==null||actual!=expected)throw new AssertionError("null exception parity");checks++;}}}
 static void parity(){
  nulls();
  for(int c=0;c<=65535;c++){
    String s=String.valueOf((char)c),low=String.valueOf(Character.toLowerCase((char)c)),upper=String.valueOf(Character.toUpperCase((char)c));
    check(s,low);check("AA"+s+" ZZ",upper);check(s+"a"+s,s);check("A"+s+"B",low+"b");
  }
  System.out.println("all BMP code units passed, assertions="+checks);
  for(int cp=0x10000;cp<=0x10ffff;cp++){
    String s=new String(Character.toChars(cp)),l=new String(Character.toChars(Character.toLowerCase(cp)));
    check("X"+s+"Y",l);
  }
  System.out.println("all supplementary scalars passed, assertions="+checks);
  String[] edges={"","a","A","aaaAA","ß","SS","İ","i","ı","I","Σ","ς","σ","K","k","Ｋ","K","ﬀ","ff","𐐀","𐐨","😀","\uD800","\uDC00","\uD800x\uDC00","a\u0000B","a\u0307", "\u202E","ç","Ç","e\u0301","é"};
  Locale old=Locale.getDefault();try{for(Locale l:new Locale[]{Locale.ROOT,Locale.US,Locale.GERMANY,Locale.forLanguageTag("tr-TR"),Locale.forLanguageTag("ar-EG"),Locale.forLanguageTag("lt-LT")}){Locale.setDefault(l);for(String a:edges)for(String b:edges){check(a,b);check("A"+a+"Z"+b,b);}}}finally{Locale.setDefault(old);}
  Random r=new Random(123504);for(int i=0;i<50000;i++){
    StringBuilder a=new StringBuilder(),b=new StringBuilder();int n=r.nextInt(512);for(int j=0;j<n;j++)a.append((char)r.nextInt(65536));
    if(n>0&&r.nextBoolean()){int from=r.nextInt(n),to=from+r.nextInt(n-from+1);for(int j=from;j<to;j++){char c=a.charAt(j);b.append(r.nextBoolean()?Character.toUpperCase(c):c);}}
    else {int m=r.nextInt(130);for(int j=0;j<m;j++)b.append((char)r.nextInt(65536));}
    check(a.toString(),b.toString());
  }
  for(int n:new int[]{128,129,512,4096,10000})for(int m:new int[]{15,16,17,64,128}){
    check("a".repeat(n)+"z","a".repeat(m)+"c");check("a".repeat(n)+"z","A".repeat(m)+"z");check("Α".repeat(n)+"Σ","α".repeat(m)+"σ");
  }
  for(int m:new int[]{8191,8192,8193}){check("a".repeat(m+8)+"b","a".repeat(m)+"c");check("a".repeat(m+8)+"b","a".repeat(m)+"b");}
 }
 record Case(String a,String b){}
 static Case[][] corpora(int rows,boolean longer){
  String[] words={"SampleStickerPack", "Purrfect Cat Emotions", "animated reaction collection", "Наліпки для чату", "Смешные котики", "Été Café", "GreenTea_2027", "Music player controls", "Σειρά χαρακτήρων", "İstanbul", "Альбом фотографій", "🎬 emoji", "CaseSensitiveLabel", "KELVINK", "普通文本", "test account display"};
  Random random=new Random(rows+(longer?10000:0));Case[][] result=new Case[6][rows];
  for(int j=0;j<result.length;j++)for(int i=0;i<rows;i++){
    String a=words[random.nextInt(words.length)]+random.nextInt(10000),b;
    if(longer&&i%3==0){a="a".repeat(1024)+"z";b="a".repeat(64)+(i%2==0?"z":"c");}
    else {if(longer)a=(a+" ").repeat(32);if(random.nextInt(100)<45){int x=random.nextInt(a.length()),y=Math.min(a.length(),x+1+random.nextInt(longer?32:10));b=a.substring(x,y).toUpperCase(Locale.ROOT);}else b=words[random.nextInt(words.length)];}
    result[j][i]=new Case(a,b);
  }return result;
 }
 static long run(int mode,Case[] cases){long s=0;for(Case c:cases)s+=call(mode,c.a,c.b);return s;}
 static long allocated(){return ((com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(Thread.currentThread().threadId());}
 static double percentile(long[] a,double p,int n){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1]/1000.0/n;}
 static void bench(int rows,int rounds,boolean longer){Case[][] c=corpora(rows,longer);Random rnd=new Random(rows);
   int warm=longer?12:100;for(int j=0;j<warm;j++)for(int m=0;m<6;m++)sink+=run(m,c[j%6]);
   long[][] ns=new long[6][rounds],bytes=new long[6][rounds];for(int i=0;i<rounds;i++){Case[] a=c[rnd.nextInt(6)];int shift=rnd.nextInt(6);for(int j=0;j<6;j++){int m=(shift+j)%6;long b=allocated(),t=System.nanoTime();long s=run(m,a);ns[m][i]=System.nanoTime()-t;bytes[m][i]=allocated()-b;sink+=s;}}
   String[] names={"old","java_first","java_ASCII","java_bounded_KMP","rust_JNI_folded","production_java_adaptive"};for(int m=0;m<6;m++){Arrays.sort(bytes[m]);System.out.printf(Locale.ROOT,"rows=%d long=%s mode=%s median_us_per_pair=%.3f p95_us_per_pair=%.3f JVM_bytes_per_pair=%.1f%n",rows,longer,names[m],percentile(ns[m],.5,rows),percentile(ns[m],.95,rows),(double)bytes[m][rounds/2]/rows);}
 }
 public static void main(String[] args){System.load(Path.of("libindex.so").toAbsolutePath().toString());parity();if(Arrays.asList(args).contains("--bench")){bench(20,800,false);bench(1000,400,false);bench(60,60,true);}System.out.println("TOTAL exact assertions="+checks+" sink="+sink);}
}
