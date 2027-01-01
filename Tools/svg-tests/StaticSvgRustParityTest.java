package org.telegram.messenger.yumigram.media;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.xml.sax.SAXException;

public final class StaticSvgRustParityTest {
    private static final Random R=new Random(0x7929834b);
    private static int accepted,rejected,cases,sceneCases; private static long coords,assertions;
    private static boolean PRESENT;
    private static volatile int sink;
    private static final ThreadMXBean BEAN=(ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final long TID=Thread.currentThread().getId();
    private static void check(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
    private static List<StaticSvgPathLegacy.Command> legacy(String s) {
        try{return StaticSvgPathLegacy.read(s);}catch(SAXException ex){return null;}
    }
    private static List<StaticSvgPath.Command> selected(String s) {
        try{return StaticSvgPath.read(s,true);}catch(SAXException ex){return null;}
    }
    private static void equal(List<StaticSvgPathLegacy.Command> a,List<StaticSvgPath.Command> b,String s,boolean count) {
        assertions++;
        if(a==null || b==null) { if(a!=null || b!=null)throw new AssertionError("acceptance differs: "+escape(s)); return; }
        if(a.size()!=b.size())throw new AssertionError("command count differs: "+escape(s));
        for(int i=0;i<a.size();i++) {
            var x=a.get(i);var y=b.get(i);assertions++;
            if(x.command()!=y.command()||x.coordinates().size()!=y.coordinates().size())throw new AssertionError("command differs: "+escape(s));
            for(int j=0;j<x.coordinates().size();j++) {assertions++;if(count)coords++;
                if(Float.floatToRawIntBits(x.coordinates().get(j))!=Float.floatToRawIntBits(y.coordinates().get(j)))
                    throw new AssertionError("exact float bits differ: "+escape(s));
            }
        }
    }
    private static void compare(String s){
        cases++; var a=legacy(s); var b=StaticSvgPathNative.tryRead(s);
        if(a==null)rejected++;else accepted++;
        if(PRESENT) equal(a,b,s,true);
        else check(b==null,"unexpected output from unavailable native");
        equal(a,selected(s),s,false);
    }
    private static String escape(String s){return s.replace("\u0000","\\0").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t");}
    private static final String[] GAP={" ",","," , ","\t","\r\n", "\t,\r\n"};
    private static final String[] EDGE={"0","-0","+0","-0.00000","+.0","-.0",".12345","-4096","4096.00001","-4096.00001","4095.99999","00000.00001","+00001.10001",".00001"};
    private static String num(){if(R.nextInt(5)==0)return EDGE[R.nextInt(EDGE.length)]; int a=R.nextInt(4096),f=R.nextInt(100000);String frac=Integer.toString(f);return (R.nextBoolean()?"-":R.nextBoolean()?"+":"")+a+(R.nextBoolean()?"."+"0".repeat(5-frac.length())+frac:"");}
    private static String path(int commands){
        StringBuilder s=new StringBuilder("M").append(num()).append(GAP[R.nextInt(GAP.length)]).append(num());
        boolean closed=false; char[] choices={'M','L','H','V','C','Q','Z'};
        for(int j=1;j<commands;j++){
            char c=j==1?'L':closed?'M':choices[R.nextInt(choices.length)];
            s.append(R.nextBoolean()?" ":"").append(c);
            int n=switch(c){case 'L','M'->2;case 'H','V'->1;case 'Q'->4;case 'C'->6;default->0;};
            for(int k=0;k<n;k++)s.append(k==0?(R.nextBoolean()?"":" "):GAP[R.nextInt(GAP.length)]).append(num());
            closed=c=='Z';
        }
        if(R.nextBoolean())s.append(" \r\t\u0000\f\u001f");
        return s.toString();
    }
    private static String fixture(int commands){StringBuilder s=new StringBuilder("M1.2 2.3");for(int j=1;j<commands;j++){if(j%6==0)s.append(" C1.23 2.34 3.45 4.56 5.67 6.78");else if(j%6==1)s.append(" Q1.23 2.34 3.45 4.56");else s.append(" L123.12 -123.33");}return s.toString();}
    private static byte[] scene(String... paths){StringBuilder s=new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 400 400\">");for(String p:paths)s.append("<path fill=\"#abc\" d=\"").append(p).append("\"/>");s.append("</svg>");return s.toString().getBytes(StandardCharsets.UTF_8);}
    private static void sceneCompare(byte[] data){sceneCases++;var a=StaticSvgPrimitivesLegacy.read(data);var b=StaticSvgPrimitives.read(data);check(Objects.equals(a==null?null:a.toString(),b==null?null:b.toString()),"whole scene differs");}
    private static void correctness(boolean full){
        for(String s:new String[]{"","M0 0","M0 0 L1 2","M0 0 L1-2","M0 0 L1,2","M0 0 L1 ,2","M0 0 L1.2.3","M0 0 L0 -0.0", "M0 0 Q4096.00001 2 3 4","M0 0 Q4096.00025 2 3 4","M0 0 Z M1 2 L3 4 Z","M0 0 ZL1 2","M0 0 L1 2\u0000\f\r\t","M0\f0 L1 2","M0 0 L1 2\u001fX","M0 0L1 2,","M0 0L1 2\u0085","M0 0 L1 2\ud800","M0 0 L1 2\udc00","M0 0 L1 2😀","M0 0 L1 2\u00a0","M0 0 L1 2\n","M000000 0 L1 2","M0 0 L.123456 2","M0 0 L1. 2","M0 0 L1e2 3","M0 0 L１ ２","M0 0 L1 .2","M,0 0 L1 2", "M0 0 L1 2 "+"L1 2 ".repeat(126),"M0 0 L1 2 "+"L1 2 ".repeat(127),"M0 0 L1 2"+" ".repeat(4086),"M0 0 L1 2"+" ".repeat(4087)})compare(s);
        char[] chars={'M','L','Q','C','Z','m','x','0','1','9','.',',','-','+',' ','\t','\r','\n','\u0000','\f','\u001f','\u00a0','\ud800','\udc00'};
        for(int i=0;i<(full?24000:256);i++) {String s=path(2+R.nextInt(70));compare(s);if(s.length()>0){int p=R.nextInt(s.length());compare(s.substring(0,p)+chars[R.nextInt(chars.length)]+s.substring(p+1));}}
        for(int i=0;i<(full?4000:64);i++) {
            StringBuilder s=new StringBuilder("M0 0");int count=1+R.nextInt(127);
            for(int j=0;j<count;j++)s.append(" C").append(R.nextInt(8)).append(" 0 -0 .00001 +1 2");
            compare(s.toString());
        }
        compare("M0 0"+" C0 0 0 0 0 0".repeat(127));
        compare("M0 0"+" C0 0 0 0 0 0".repeat(128));
        for(int i=0;i<(full?80000:512);i++){StringBuilder s=new StringBuilder(i%3==0?"M0 0 L1 2":i%3==1?"M0 0 L":"");for(int j=R.nextInt(48);j>0;j--)s.append(chars[R.nextInt(chars.length)]);compare(s.toString());}
        if(full)for(char a:chars)for(char b:chars)for(char c:chars){String t=""+a+b+c;compare("M0 0 L1 2"+t);compare("M0"+t+"0 L1 2");compare("M0 0 L"+t+" 2");}
        // Systematic float boundary and raw negative zero equivalence for every
        // decimal suffix around the accepted cap and ordinary integer ranges.
        for(int i=0;i<(full?100000:512);i++){String frac=Integer.toString(i);frac="0".repeat(5-frac.length())+frac;compare("M-0.00000 0 L4096."+frac+" -1."+frac);compare("M.00001 -.00001 L-4096."+frac+" +0."+frac);}
        if(full)for(int unit=0;unit<=65535;unit++) {
            compare("M0"+(char)unit+"0 L1 2");
            compare("M0 0 L1 2"+(char)unit);
        }
        for(int n:new int[]{2,8,32,64,100,120,128})sceneCompare(scene(fixture(n)));
        sceneCompare(scene(fixture(100),fixture(100),fixture(100)));
        sceneCompare(scene(fixture(110),fixture(110),fixture(110)));
        for(String p:new String[]{"M0 0 L1-2","M0 0 l1 2","M0 0 L4096.00001 2","M0 0 L-0 2 Z","M0 0 L1.2.3 2","M0 0 L1 2\u0000", "M0 0 & L1 2","M0 0 L1 2\" src=\"http://invalid"})sceneCompare(scene(p));
        byte[] evil="<!DOCTYPE svg [<!ENTITY x SYSTEM 'file:///nonexistent'>]><svg xmlns='http://www.w3.org/2000/svg'><path d='&x;'/></svg>".getBytes(StandardCharsets.UTF_8);sceneCompare(evil);
        for(int[] reply:new int[][]{ {}, {'M',0,0}, {'M',0,0,'L'}, {'M',0,0,'l',0,0},
                {'M',0,0,'L',0x7f800000,0}, {'M',0,0,'L',0x7fc00000,0},
                {'M',0,0,'L',Float.floatToRawIntBits(4097f),0}, {'Z'}, {'M',0,0,'Z','L',0,0},
                {'M',0,0,0x1004c,0,0}, new int[128*7+1] }) {
            check(StaticSvgPathNative.decode(reply)==null,"decoder rejected malformed wire");
        }
        var decoded=StaticSvgPathNative.decode(new int[]{'M',0x80000000,0,'L',0,0});
        check(decoded!=null && Float.floatToRawIntBits(decoded.get(0).coordinates().get(0))==0x80000000,"negative zero decode");
        try{decoded.add(decoded.get(0));throw new AssertionError("mutable command list");}catch(UnsupportedOperationException good){assertions++;}
        try{decoded.get(0).coordinates().add(1f);throw new AssertionError("mutable coordinate list");}catch(UnsupportedOperationException good){assertions++;}
        try{StaticSvgPath.read(null,true);throw new AssertionError("null accepted");}catch(NullPointerException good){assertions++;}catch(SAXException wrong){throw new AssertionError(wrong);}
        try{check(StaticSvgPath.read("M0 0 L1 2").equals(StaticSvgPath.read("M0 0 L1 2",true)),"default entry parity");}catch(SAXException e){throw new AssertionError(e);}
        System.out.printf("PASS actual Java/native SVG path present=%s: %d cases accepted=%d rejected=%d coords=%d assertions=%d whole-scene cases=%d%n",PRESENT,cases,accepted,rejected,coords,assertions,sceneCases);
    }
    private static long[] sample(String path,byte[] scene,boolean fast){long m=BEAN.getThreadAllocatedBytes(TID),t=System.nanoTime();try{if(scene==null){var v=StaticSvgPath.read(path,fast);sink^=v.size();}else{if(fast){var v=StaticSvgPrimitives.read(scene);if(v==null)throw new AssertionError("bad scene");sink^=v.items().size();}else{var v=StaticSvgPrimitivesLegacy.read(scene);if(v==null)throw new AssertionError("bad scene");sink^=v.items().size();}}}catch(SAXException e){throw new AssertionError(e);}return new long[]{System.nanoTime()-t,BEAN.getThreadAllocatedBytes(TID)-m};}
    private static long q(long[] v,double p){v=v.clone();Arrays.sort(v);return v[(int)Math.ceil(v.length*p)-1];}
    private static void bench(String label,String p,byte[] s,int warm,int count){for(int i=0;i<warm;i++){sample(p,s,(i&1)==0);sample(p,s,(i&1)!=0);}long[] a=new long[count],b=a.clone(),ma=a.clone(),mb=a.clone();for(int i=0;i<count;i++){long[] x,y;if((i&1)==0){x=sample(p,s,false);y=sample(p,s,true);}else{y=sample(p,s,true);x=sample(p,s,false);}a[i]=x[0];ma[i]=x[1];b[i]=y[0];mb[i]=y[1];}System.out.printf(Locale.ROOT,"%s Java %.2f/%.2f us Rust %.2f/%.2f us alloc %d→%d B%n",label,q(a,.5)/1e3,q(a,.95)/1e3,q(b,.5)/1e3,q(b,.95)/1e3,q(ma,.5),q(mb,.5));}
    public static void main(String[] args){if(args.length!=3)throw new IllegalArgumentException("native.so present|old-v1|absent|mismatch|no-jni full|quick|bench");PRESENT=args[1].equals("present");if(!args[1].equals("no-jni"))System.load(args[0]);check((StaticSvgPathNative.tryRead("M0 0L1 2")!=null)==PRESENT,"actual native capability");if(!args[2].equals("bench"))correctness(args[2].equals("full"));else{check(PRESENT,"benchmark needs actual native");BEAN.setThreadAllocatedMemoryEnabled(true);for(int n:new int[]{2,16,64,120})bench(n+" commands",fixture(n),null,250,400);bench("1 medium scene",null,scene(fixture(16)),150,200);bench("1 dense scene",null,scene(fixture(120)),150,200);bench("3 dense paths scene",null,scene(fixture(100),fixture(100),fixture(100)),150,200);}}
}
