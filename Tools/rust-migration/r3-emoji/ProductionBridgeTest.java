package org.telegram.messenger;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

public final class ProductionBridgeTest {
    static int checks;
    static volatile long sink;
    static Method nativeMethod;
    static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    static int[] invokeNative(String text,char[] membership,boolean has,int initial){
        try{return (int[])nativeMethod.invoke(null,text,membership,has,initial);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    static String format(List<Emoji.EmojiSpanRange> rs,int[] counter){
        if(rs==null)return "null";
        StringBuilder out=new StringBuilder();
        out.append(counter==null?"-":Integer.toString(counter[0]));
        for(Emoji.EmojiSpanRange r:rs){
            out.append('|').append(r.start).append(':').append(r.end).append(':');
            for(int i=0;i<r.code.length();i++){
                int x=r.code.charAt(i);
                for(int s=12;s>=0;s-=4)out.append("0123456789abcdef".charAt((x>>s)&15));
            }
        }
        return out.toString();
    }
    static String rawFormat(String text,int[] wire,boolean has){
        if(wire==null)return "null";
        check(wire[0]==0x454d4a31 && wire[1]==(has?1:0),"raw envelope");
        StringBuilder out=new StringBuilder();
        out.append(has?Integer.toString(wire[2]):"-");
        int p=4;
        for(int i=0;i<wire[3];i++){
            out.append('|').append(wire[p++]).append(':').append(wire[p++]).append(':');
            int n=wire[p++];
            for(int j=0;j<n;j++){
                int x=wire[p++];
                for(int s=12;s>=0;s-=4)out.append("0123456789abcdef".charAt((x>>s)&15));
            }
        }
        check(p==wire.length,"raw exact end");
        return out.toString();
    }
    static String hex(String code){
        char[] a=new char[code.length()/4];
        for(int i=0;i<a.length;i++)a[i]=(char)Integer.parseInt(code.substring(i*4,i*4+4),16);
        return new String(a);
    }
    static int[] cloned(int[] c){return c==null?null:c.clone();}
    static String original(CharSequence s,int[] only){return format(LegacyEmoji.parseEmojis(s,only),only);}
    static String actual(CharSequence s,int[] only){return format(Emoji.parseEmojis(s,only),only);}
    static char[] membership(){
        char[] a=new char[EmojiData.dataCharsMap.size()];
        int i=0;
        for(Character c:EmojiData.dataCharsMap.keySet())if(c!=null)a[i++]=c;
        return Arrays.copyOf(a,i);
    }
    static void ownerChecks(String mode){
        boolean enabled=BuildConfig.YUMI_CORE_QA_EXPERIMENT;
        int[] only={7};
        int[] invocations={0};
        EmojiRustBridge.NativeParser bad=(s,m,h,v)->{invocations[0]++;return new int[]{0,1,0,0};};
        var result=EmojiRustBridge.tryParse("ordinary text",only,bad);
        check(invocations[0]==0,"plain never JNI");
        check(enabled?result!=null && result.isEmpty() && only[0]==0:result==null && only[0]==7,"plain QA guard");
        only[0]=7;
        check(EmojiRustBridge.tryParse("☕",only,bad)==null && invocations[0]==0 && only[0]==7,"short emoji legacy");
        check(EmojiRustBridge.tryParse("😀".repeat(1024),only,bad)==null && invocations[0]==0,"dense emoji legacy");
        String longInput="plain words ".repeat(256)+"☕";
        check(EmojiRustBridge.tryParse(longInput,only,bad)==null && only[0]==7,"bad result fallback atomic");
        check(invocations[0]==(enabled?1:0),"long candidate selected only QA");
        EmojiRustBridge.NativeParser thrown=(s,m,h,v)->{throw new UnsatisfiedLinkError("fixture");};
        check(EmojiRustBridge.tryParse(longInput,only,thrown)==null && only[0]==7,"linkage fallback");
        check(actual(new StringBuilder(longInput),new int[]{5}).equals(original(longInput,new int[]{5})),"mutable sequence fallback");
        // A backend attempting to change the membership map mid-call cannot
        // publish its output even if it provides a structurally valid wire.
        EmojiRustBridge.NativeParser mutating=(s,m,h,v)->{
            EmojiData.dataCharsMap.put((char)0x2100,true);
            return new int[]{0x454d4a31,1,123,0};
        };
        check(EmojiRustBridge.tryParse(longInput,only,mutating)==null && only[0]==7,"map mutation fallback");
        EmojiData.dataCharsMap.remove((char)0x2100);
        // Java remains authority for a legitimately changed membership table.
        EmojiData.dataCharsMap.put((char)0x2100,true);
        String changed="plain words ".repeat(256)+"\u2100";
        check(actual(changed,new int[]{6}).equals(original(changed,new int[]{6})),"dynamic map parity");
        EmojiData.dataCharsMap.remove((char)0x2100);
        int[][] invalid={
            {0x454d4a31,0,1,0}, {0x454d4a31,1,123,-1},
            {0x454d4a31,1,7,1,0,999,0}, {0x454d4a31,1,7,1,0,1,-1},
            {0x454d4a31,1,7,1,0,1,1,-1}, {0x454d4a31,1,7,1,0,1,2,0x41},
            {0x454d4a31,1,7,0,42}, {0x454d4a31,1,7,2,0,1,0,0,1,0},
            {0x454d4a31,1,123,0}
        };
        for(int[] wire:invalid)check(EmojiRustBridge.decode("a",only,wire)==null && only[0]==7,"invalid wire atomic");
        check(EmojiRustBridge.decode("a",only,new int[]{0x454d4a31,1,7,0})!=null && only[0]==7,"valid counter applied");
        // Native bounds, absence and incompatible ABI are distinct.
        int[] w=invokeNative(longInput,membership(),false,0);
        check((w!=null)==mode.equals("present"),"native capability mode");
        check(invokeNative("a".repeat(16385),membership(),true,0)==null,"native input cap");
        check(invokeNative("a",new char[513],true,0)==null,"native map cap");
    }
    static long work(int mode,String[] corpus,int count){
        long sum=0;
        for(int i=0;i<count;i++){
            String s=corpus[i%corpus.length];
            int[] only={0};
            var rs=mode==0?LegacyEmoji.parseEmojis(s,only):Emoji.parseEmojis(s,only);
            sum+=only[0]+rs.size();
            for(Emoji.EmojiSpanRange r:rs)sum+=r.start+r.end+r.code.length();
        }
        sink=sum;
        return sum;
    }
    static void bench(String label,String[] corpus,int count){
        int rounds=13;
        for(int i=0;i<4;i++)for(int m=0;m<2;m++)work(m,corpus,count);
        double[][] obs=new double[2][rounds];
        for(int j=0;j<rounds;j++)for(int step=0;step<2;step++){
            int m=(step+j)%2;
            long t=System.nanoTime();work(m,corpus,count);
            obs[m][j]=(System.nanoTime()-t)/(double)count;
        }
        for(int m=0;m<2;m++){
            Arrays.sort(obs[m]);
            System.out.printf(Locale.ROOT,"%s %s median %.1f ns p95 %.1f ns (%d x %d calls)%n",
                label,m==0?"legacy":"actual-qa-owner",obs[m][rounds/2],obs[m][rounds-1],count,rounds);
        }
    }
    public static void main(String[] args)throws Exception{
        System.load(args[0]);
        String mode=args[1];
        nativeMethod=EmojiRustBridge.class.getDeclaredMethod("parseNative",String.class,char[].class,boolean.class,int.class);
        nativeMethod.setAccessible(true);
        ownerChecks(mode);
        int cases=0,nativeCases=0,decoded=0,conservativeFallback=0;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(System.in))){
            for(String line=in.readLine();line!=null;line=in.readLine()){
                int sp=line.indexOf(' ');
                String prefix=line.substring(0,sp);
                int[] initial=prefix.equals("-")?null:new int[]{Integer.parseInt(prefix)};
                String s=hex(line.substring(sp+1));
                String expected=original(s,cloned(initial));
                check(expected.equals(actual(s,cloned(initial))),"actual owner mismatch row "+cases);
                if(mode.equals("present") && s.length()<=16384) {
                    int[] wire=invokeNative(s,membership(),initial!=null,initial==null?0:initial[0]);
                    check(wire!=null && expected.equals(rawFormat(s,wire,initial!=null)),"native wire mismatch row "+cases);
                    int[] copy=cloned(initial);
                    var r=EmojiRustBridge.decode(s,copy,wire);
                    if(r==null){
                        if(copy!=null)check(copy[0]==initial[0],"conservative fallback counter");
                        conservativeFallback++;
                    }else{
                        check(expected.equals(format(r,copy)),"native decoded mismatch row "+cases);
                        decoded++;
                    }
                    nativeCases++;
                }
                cases++;
            }
        }
        System.out.println(mode+" QA="+BuildConfig.YUMI_CORE_QA_EXPERIMENT+" owner cases="+cases+
            " native wire="+nativeCases+" decoded="+decoded+" conservative rejects="+conservativeFallback+" assertions="+checks);
        if(args.length>2 && args[2].equals("benchmark")){
            bench("plain-short",new String[]{"hello world","Привіт друже","a regular test 123 #"," \t\n"},65536);
            bench("mixed-short",new String[]{"hello world","Привіт! 🇺🇦","a 👩‍❤️‍💋‍👩 b","☕"},32768);
            bench("long-low-density",new String[]{"regular words ".repeat(250)+"☕","мова і текст ".repeat(250)+"😀","some early ☕ "+"plain ASCII ".repeat(250)},2048);
            bench("long-dense",new String[]{"😀".repeat(1024),"🧑🏽‍🚒 ".repeat(300)},1024);
            System.out.println("Host only checksum="+sink);
        }
    }
}
