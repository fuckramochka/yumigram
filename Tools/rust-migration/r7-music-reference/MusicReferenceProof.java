package org.telegram.ui.music;

import java.util.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

public final class MusicReferenceProof {
    static native boolean nativeParse(char[] chars,int[] offsets,long[] parsed);
    private static long checks;
    private static volatile Object sink;

    /** Exact original load parser (the map assembly remains unchanged). */
    static boolean oldParse(String ref,long[] value) {
        String[] parts=ref.split(":");
        if(parts.length<3)return false;
        try{value[0]=Long.parseLong(parts[0]);value[1]=Integer.parseInt(parts[1]);return true;}
        catch(NumberFormatException ignored){return false;}
    }

    static long[] packNative(List<String> refs){
        int[] offsets=new int[refs.size()+1];int chars=0;
        for(int i=0;i<refs.size();i++){String ref=refs.get(i);if(ref.length()>4_194_304-chars)return null;chars+=ref.length();offsets[i+1]=chars;}
        char[] text=new char[chars];
        for(int i=0;i<refs.size();i++)refs.get(i).getChars(0,refs.get(i).length(),text,offsets[i]);
        long[] parsed=new long[refs.size()*3];
        return nativeParse(text,offsets,parsed)?parsed:null;
    }

    static void compare(List<String> keys){
        long[] results=packNative(keys);
        if(results==null)throw new AssertionError("native path rejected eligible corpus");
        long[] a=new long[2],b=new long[2];
        for(int i=0;i<keys.size();i++){
            String key=keys.get(i);
            boolean ok=oldParse(key,a),direct=MusicReferenceParser.parse(key,b);
            if(ok!=direct||ok&&(a[0]!=b[0]||a[1]!=b[1]))throw new AssertionError("direct mismatch: "+key);
            checks++;
            long status=results[i*3];
            if(status==-1){direct=MusicReferenceParser.parse(key,b);}
            else{if(status!=0&&status!=1)throw new AssertionError("bad status");direct=status==1;if(direct){b[0]=results[i*3+1];b[1]=results[i*3+2];}}
            if(ok!=direct||ok&&(a[0]!=b[0]||a[1]!=b[1]))throw new AssertionError("native mismatch: "+key);
            checks++;
        }
    }

    static void parity(){
        var keys=new ArrayList<String>();
        String[] edge={"","1","1:2","1:2:","1:2::","1:2:::","1:2: :","1:2::3::",":2:3","1::3",
            "1:2:3","-1:+2:3","-9223372036854775808:-2147483648:x","9223372036854775807:2147483647:x",
            "9223372036854775808:1:x","-9223372036854775809:1:x","1:2147483648:x","1:-2147483649:x",
            "+:1:x","1:-:x","1:２:x","١٢:३४:x","1: 2:x","1:2:x😀","１:２:３","𝟙:𝟚:x",
            "-00000000000000000000000000:+00002:x","1:2:\u0000","1:\u0000:x","1:2:\ud800","\ud800:2:x"};
        keys.addAll(Arrays.asList(edge));
        for(char ch=0;ch<65535;ch++){
            if(Character.digit(ch,10)>=0){keys.add(ch+":2:x");keys.add("1:"+ch+":x");}
        }
        Random r=new Random(101);
        String tokens="0123456789+-: abc\u0000\u0660\u0665\u096f\uff10\ud800";
        for(int i=0;i<15000;i++) {
            if(i%3==0)keys.add(r.nextLong()+":"+r.nextInt()+":"+r.nextLong());
            else {
                int len=r.nextInt(80);StringBuilder b=new StringBuilder();
                for(int j=0;j<len;j++)b.append(tokens.charAt(r.nextInt(tokens.length())));
                keys.add(b.toString());
            }
        }
        keys.add("0".repeat(10000)+"1:2:x");
        keys.add("1:+"+"0".repeat(10000)+"2:x");
        keys.add("-"+"0".repeat(10000)+"9223372036854775808:-2147483648:x");
        compare(keys);
        var actualOrder=new ArrayList<>(keys);
        actualOrder.add("+1:0002:3");actualOrder.add("1:2:other");
        actualOrder.add("1:2:other"); // same normalized dialog/message, last key wins as before
        Set<String> cached=new HashSet<>();for(int i=0;i<actualOrder.size();i+=13)cached.add(actualOrder.get(i));
        if(!MusicReferenceOwnerProof.old(actualOrder,cached).equals(MusicReferenceOwnerProof.current(actualOrder,cached)))
            throw new AssertionError("actual controller map assembly or duplicate/cached identity differs");
        System.out.printf(Locale.ROOT,"PASS %,d exact old/direct and native/fallback parse assertions%n",checks);
    }

    static List<String> keys(int n) {
        var refs=new ArrayList<String>(n);Random r=new Random(97);
        for(int i=0;i<n;i++)refs.add((-1000000000000L-i%127)+":"+(i*7+3)+":"+r.nextLong());
        return refs;
    }
    static Object run(List<String> refs,int mode){
        if(mode==0)return MusicReferenceOwnerProof.old(refs,Collections.emptySet());
        if(mode==1)return MusicReferenceOwnerProof.current(refs,Collections.emptySet());
        long[] values=new long[2],packed=packNative(refs);
        if(mode==2&&packed==null)throw new AssertionError("native candidate declined");
        Map<Long,ArrayList<Integer>> missingByDialog=new HashMap<>();
        Map<String,String> dialogMidToRef=new HashMap<>();
        for(int i=0;i<refs.size();i++){
            String ref=refs.get(i);boolean ok;
            {long status=packed[i*3];if(status==-1)ok=MusicReferenceParser.parse(ref,values);
                else{ok=status==1;if(ok){values[0]=packed[i*3+1];values[1]=packed[i*3+2];}}}
            if(!ok)continue;
            long dialog=values[0];int mid=(int)values[1];
            ArrayList<Integer> list=missingByDialog.get(dialog);
            if(list==null){list=new ArrayList<>();missingByDialog.put(dialog,list);}
            list.add(mid);dialogMidToRef.put(dialog+":"+mid,ref);
        }
        return List.of(missingByDialog,dialogMidToRef);
    }

    @SuppressWarnings("deprecation")
    static void timing(){
        ThreadMXBean bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();bean.setThreadAllocatedMemoryEnabled(true);
        long id=Thread.currentThread().getId();
        Random r=new Random(456);
        for(int n:new int[]{1000,10000,50000}){
            var refs=keys(n);
            if(!run(refs,0).equals(run(refs,1))||!run(refs,0).equals(run(refs,2)))throw new AssertionError("maps differ");
            long[][] elapsed=new long[3][61],bytes=new long[3][61];int[] order={0,1,2};
            for(int i=-25;i<61;i++){
                for(int j=2;j>0;j--){int k=r.nextInt(j+1),v=order[k];order[k]=order[j];order[j]=v;}
                for(int backend:order){
                    long ab=bean.getThreadAllocatedBytes(id),st=System.nanoTime();
                    sink=run(refs,backend);
                    long d=System.nanoTime()-st,alloc=bean.getThreadAllocatedBytes(id)-ab;
                    if(i>=0){elapsed[backend][i]=d;bytes[backend][i]=alloc;}
                }
            }
            for(int mode=0;mode<3;mode++){
                Arrays.sort(elapsed[mode]);Arrays.sort(bytes[mode]);
                System.out.printf(Locale.ROOT,"n=%d mode=%d median_ms=%.3f p95_ms=%.3f allocation_bytes=%d%n",
                    n,mode,elapsed[mode][30]/1e6,elapsed[mode][58]/1e6,bytes[mode][30]);
            }
        }
    }
    public static void main(String[]args){System.load(args[0]);if(args.length==1)parity();else timing();}
}
