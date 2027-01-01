package org.telegram.ui.Components;
import java.util.*;
import android.text.SpannableString;

public final class DiffMaskTest {
    static int checks;
    static volatile long sink;
    static native String maskNative(String s);
    static void check(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
    static void compare(String text){
        String expected=LegacyMarkdownParser.maskDiff(text);
        check(expected.equals(MarkdownParser.maskDiff(text)),"immutable String parity");
        check(expected.equals(MarkdownParser.maskDiff(new SpannableString(text))),"immutable SpannableString parity");
        check(expected.equals(MarkdownParser.maskDiff(new StringBuilder(text))),"legacy mutable sequence parity");
        if(text.length()<=65536)check(expected.equals(maskNative(text)),"native exact UTF16 parity");
        check(expected.length()==text.length(),"exact offsets");
    }
    static void runCases(){
        compare("");compare("\n");compare("\n\n");compare("\r\n");compare("+++");compare("+++ ");
        compare("--- a\n+++ b\n@@ hunk\n+a\n-b\n context\n");
        for(int i=0;i<65536;i++)compare(String.valueOf((char)i));
        char[] alphabet={0,10,13,32,43,45,64,9,65,0x400,0xd800,0xdc00,0xdfff,0xfe0f,0xffff};
        for(char a:alphabet)for(char b:alphabet)for(char c:alphabet)compare(new String(new char[]{a,b,c}));
        Random r=new Random(0x44494646L);
        for(int i=0;i<24000;i++){
            char[] s=new char[r.nextInt(300)];
            for(int j=0;j<s.length;j++)s[j]=r.nextInt(4)==0?(char)r.nextInt(65536):alphabet[r.nextInt(alphabet.length)];
            compare(new String(s));
        }
        compare("+x".repeat(32768));compare("+x".repeat(32769));
        compare("meta ".repeat(10000)+"\n+\ud800\udfff\n");
        // Override neither text nor its toString() for the bulk route. Any
        // arbitrary CharSequence bypasses toString and uses source chars.
        CharSequence odd=new CharSequence(){
            public int length(){return 4;}
            public char charAt(int n){return "+\ud800a\n".charAt(n);}
            public CharSequence subSequence(int a,int b){return "+\ud800a\n".subSequence(a,b);}
            public String toString(){return "incorrect";}
        };
        check(MarkdownParser.maskDiff(odd).equals(LegacyMarkdownParser.maskDiff(odd)),"arbitrary sequence fallback");
        check(maskNative("x".repeat(65537))==null,"native length cap");
        System.out.println("Exact UTF16 parity assertions="+checks);
    }
    static long work(int mode,CharSequence[] data,int count){
        long sum=0;
        for(int i=0;i<count;i++){
            CharSequence s=data[i%data.length];
            String out=mode==0?LegacyMarkdownParser.maskDiff(s):mode==1?MarkdownParser.maskDiff(s):maskNative(s.toString());
            sum+=out.length();
            if(!out.isEmpty())sum+=out.charAt(i%out.length());
        }
        sink=sum;return sum;
    }
    static void bench(String label,String[] strings,int count){
        CharSequence[] data=new CharSequence[strings.length];
        for(int i=0;i<data.length;i++)data[i]=new SpannableString(strings[i]);
        int rounds=15;
        for(int j=0;j<4;j++)for(int m=0;m<3;m++)work(m,data,count);
        double[][] samples=new double[3][rounds];
        for(int j=0;j<rounds;j++)for(int step=0;step<3;step++){
            int m=(j+step)%3;long before=System.nanoTime();work(m,data,count);samples[m][j]=(System.nanoTime()-before)/(double)count;
        }
        var bean=java.lang.management.ManagementFactory.getThreadMXBean();
        var alloc=bean instanceof com.sun.management.ThreadMXBean a && a.isThreadAllocatedMemorySupported()?a:null;
        if(alloc!=null&&!alloc.isThreadAllocatedMemoryEnabled())alloc.setThreadAllocatedMemoryEnabled(true);
        long tid=Thread.currentThread().getId();
        for(int m=0;m<3;m++){
            Arrays.sort(samples[m]);long before=alloc==null?0:alloc.getThreadAllocatedBytes(tid);
            work(m,data,count);long after=alloc==null?0:alloc.getThreadAllocatedBytes(tid);
            String name=m==0?"legacy":m==1?"bulk-java":"rust-jni";
            System.out.printf(Locale.ROOT,"%s %-10s median %.2f us p95 %.2f us Java allocation %.1f B/call (native excluded)%n",
                label,name,samples[m][rounds/2]/1000,samples[m][rounds-1]/1000,(after-before)/(double)count);
        }
    }
    public static void main(String[] args){
        System.load(args[0]);runCases();
        String diff="diff --git a/Example.java b/Example.java\n@@ -0,1 +0,1 @@\n+public void hello() { test(); }\n-// old code\n context\n";
        bench("short",new String[]{diff, "+x\n-a\n meta", "+\ud83d\udc31"},32768);
        bench("chunk-4k",new String[]{diff.repeat(40), "+добавить\n-удалить\n".repeat(200)},4096);
        bench("chunk-40k",new String[]{diff.repeat(350),("+ "+"text ".repeat(70)+"\n").repeat(100)},512);
        bench("meta-heavy",new String[]{("@@ "+"meta ".repeat(50)+"\n").repeat(150)},512);
        bench("one-long-line",new String[]{"+"+"x".repeat(60000),"%".repeat(60000)},512);
        System.out.println("Host only; actual syntax highlighting/device UI excluded; checksum="+sink);
    }
}
