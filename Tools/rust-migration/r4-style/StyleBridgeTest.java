package org.telegram.messenger;

import java.util.*;
import java.lang.reflect.*;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.TextStyleSpan.TextStyleRun;

public final class StyleBridgeTest {
    static long checks,seed=0x52545334;
    static volatile long sink;
    static Method nativeMethod;
    static final Random random = new Random(seed);
    static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static int[] nativeProject(int[] rows){
        try{return (int[])nativeMethod.invoke(null,rows);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    static void equal(List<TextStyleRun> a,List<TextStyleRun> b,String why){
        check(a!=null&&b!=null&&a.size()==b.size(),why+" lengths "+(a==null?-1:a.size())+" vs "+(b==null?-1:b.size()));
        for(int i=0;i<a.size();i++){
            TextStyleRun x=a.get(i),y=b.get(i);
            check(x.start==y.start&&x.end==y.end&&x.flags==y.flags&&x.urlEntity==y.urlEntity,
                why+" row "+i+" "+x.start+","+x.end+","+x.flags+" vs "+y.start+","+y.end+","+y.flags);
        }
    }
    static TLRPC.MessageEntity entity(int type,int offset,int length){
        TLRPC.MessageEntity e=switch(type){
            case 0 -> new TLRPC.TL_messageEntitySpoiler();
            case 1 -> new TLRPC.TL_messageEntityStrike();
            case 2 -> new TLRPC.TL_messageEntityUnderline();
            case 3 -> new TLRPC.TL_messageEntityBold();
            case 4 -> new TLRPC.TL_messageEntityItalic();
            case 5 -> new TLRPC.TL_messageEntityCode();
            case 6 -> new TLRPC.TL_messageEntityPre();
            case 7 -> new TLRPC.TL_messageEntityMentionName();
            case 8 -> new TLRPC.TL_inputMessageEntityMentionName();
            case 9 -> new TLRPC.TL_messageEntityTextUrl();
            case 10 -> new TLRPC.TL_messageEntityCustomEmoji();
            default -> new TLRPC.MessageEntity();
        };
        e.offset=offset;e.length=length;return e;
    }
    record Fixture(ArrayList<TLRPC.MessageEntity> entities,String text,int flags){}
    static Fixture create(int n,int textLen,int density,int flags,boolean hostile){
        var list=new ArrayList<TLRPC.MessageEntity>(n);
        for(int i=0;i<n;i++){
            if(hostile&&i%31==0){list.add(null);continue;}
            if(hostile&&i%23==0&&i>0){list.add(list.get(random.nextInt(i)));continue;}
            int s=random.nextInt(Math.max(textLen,1));
            int len=1+random.nextInt(Math.max(density,1));
            if(hostile&&i%43==0){s=-1;len=Integer.MAX_VALUE;}
            if(hostile&&i%41==0){len=Integer.MAX_VALUE;}
            if(hostile&&i%37==0){len=0;}
            if(hostile&&i%53==0){s=Integer.MAX_VALUE;}
            list.add(entity(random.nextInt(12),s,len));
        }
        return new Fixture(list,"x".repeat(textLen),flags);
    }
    static Fixture unique(int n,int overlap){
        var list=new ArrayList<TLRPC.MessageEntity>(n);
        for(int i=0;i<n;i++)list.add(entity(i%10,i*3,overlap));
        return new Fixture(list,"x".repeat(n*3+overlap),-1);
    }
    static ArrayList<TextStyleRun> classified(Fixture f){
        return LegacyMediaDataController.prepare(f.entities,f.text,f.flags);
    }
    static void caseCheck(Fixture f,boolean present,int index){
        // Exact actual dispatcher (small legacy path, safe path, legacy failure fallback).
        int[] offsets=f.entities==null?new int[0]:new int[2*f.entities.size()];
        if(f.entities!=null)for(int i=0;i<f.entities.size();i++){
            var e=f.entities.get(i);if(e!=null){offsets[2*i]=e.offset;offsets[2*i+1]=e.length;}
        }
        var expected=LegacyMediaDataController.getTextStyleRuns(f.entities,f.text,f.flags);
        equal(expected,MediaDataController.getTextStyleRuns(f.entities,f.text,f.flags),"owner "+index);
        if(f.entities!=null)for(int i=0;i<f.entities.size();i++){
            var e=f.entities.get(i);if(e!=null)check(e.offset==offsets[2*i]&&e.length==offsets[2*i+1],"source mutation");
        }
        if(f.text==null||f.text.isEmpty()||f.entities==null||f.entities.size()>1000)return;
        var prepared=classified(f);
        int[] rows=TextStyleRustBridge.pack(prepared,f.text.length());
        check(rows!=null,"pack");
        var safe=LegacyMediaDataController.getTextStyleRunsSafe(f.entities,f.text,f.flags);
        int[] java=JavaSweepControl.project(rows);
        equal(safe,TextStyleRustBridge.decode(prepared,rows,f.text.length(),java),"Java sweep "+index);
        if(present){
            int[] wire=nativeProject(rows);
            check(Arrays.equals(java,wire),"native exact packed "+index);
            equal(safe,TextStyleRustBridge.decode(prepared,rows,f.text.length(),wire),"native safe "+index);
        }
    }
    static void controls(boolean present){
        var f=unique(200,300);
        var prepared=classified(f);
        int[] rows=TextStyleRustBridge.pack(prepared,f.text.length());
        int[] called={0};
        TextStyleRustBridge.Projector bad=a->{called[0]++;return new int[]{0,0};};
        check(TextStyleRustBridge.tryProject(prepared,f.text.length(),bad)==null,"invalid backend fallback");
        check(called[0]==(BuildConfig.YUMI_CORE_QA_EXPERIMENT?1:0),"QA selected iff enabled");
        check(TextStyleRustBridge.tryProject(new ArrayList<>(),100,bad)==null,"small fallback");
        var original=TextStyleRustBridge.tryProject(prepared,f.text.length(),a->{throw new UnsatisfiedLinkError("fixture");});
        check(original==null,"linkage fallback");
        int[][] invalid={
            {0,0},{0x53545931,-1},{0x53545931,0,123},
            {0x53545931,1,0,f.text.length()+1,0,-1},
            {0x53545931,1,2,1,0,-1},
            {0x53545931,1,0,1,Integer.MIN_VALUE,-1},
            {0x53545931,1,0,1,0,prepared.size()},
            {0x53545931,2,1,3,0,-1,2,4,0,-1}
        };
        for(int[] wire:invalid)check(TextStyleRustBridge.decode(prepared,rows,f.text.length(),wire)==null,"malformed decoder");
        check((nativeProject(rows)!=null)==present,"native capability");
        check(nativeProject(new int[3])==null,"native row shape");
        check(nativeProject(new int[4004])==null,"native cap");
        if(present){
            check(nativeProject(new int[]{0,0,0,-1})==null,"invalid range");
            check(nativeProject(new int[]{1,2,0,-1,0,1,0,-1})==null,"unsorted");
            check(nativeProject(new int[]{0,2,0,1})==null,"invalid identity");
        }
    }
    static long work(int mode,Fixture[] corpus,int count){
        long sum=0;
        for(int i=0;i<count;i++){
            Fixture f=corpus[i%corpus.length];
            var rs=switch(mode){
                case 0->LegacyMediaDataController.getTextStyleRuns(f.entities,f.text,f.flags);
                case 1->MediaDataController.getTextStyleRuns(f.entities,f.text,f.flags);
                default->ControlMediaDataController.getTextStyleRuns(f.entities,f.text,f.flags);
            };
            for(TextStyleRun r:rs)sum+=r.start+r.end+r.flags+(r.urlEntity==null?0:1);
        }
        sink=sum;return sum;
    }
    static void bench(String label,int n,int count){
        Fixture[] corpus={create(n,4096,15,-1,false),create(n,4096,1500,-1,false),unique(n,300),create(n,4096,300,0xff,true)};
        for(int j=0;j<3;j++)for(int m=0;m<3;m++)work(m,corpus,count);
        int rounds=11;
        double[][] samples=new double[3][rounds];
        for(int j=0;j<rounds;j++)for(int k=0;k<3;k++){
            int m=(j+k)%3;
            long t=System.nanoTime();work(m,corpus,count);samples[m][j]=(System.nanoTime()-t)/(double)count;
        }
        for(int m=0;m<3;m++){
            Arrays.sort(samples[m]);String name=m==0?"legacy":m==1?"rust-jni-qa-owner":"java-sweep-control";
            System.out.printf(Locale.ROOT,"%s %-20s median %.2f us p95 %.2f us (%d x %d calls)%n",label,name,samples[m][rounds/2]/1000,samples[m][rounds-1]/1000,count,rounds);
        }
        var bean=java.lang.management.ManagementFactory.getThreadMXBean();
        if(bean instanceof com.sun.management.ThreadMXBean alloc && alloc.isThreadAllocatedMemorySupported()){
            if(!alloc.isThreadAllocatedMemoryEnabled())alloc.setThreadAllocatedMemoryEnabled(true);
            long tid=Thread.currentThread().getId();
            for(int m=0;m<3;m++){
                long before=alloc.getThreadAllocatedBytes(tid);
                work(m,corpus,count);
                long after=alloc.getThreadAllocatedBytes(tid);
                String name=m==0?"legacy":m==1?"rust-jni-qa-owner":"java-sweep-control";
                System.out.printf(Locale.ROOT,"%s %-20s Java thread allocated %.1f bytes/call (native heap excluded)%n",label,name,(after-before)/(double)count);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        System.load(args[0]);boolean present=args[1].equals("present");
        nativeMethod=TextStyleRustBridge.class.getDeclaredMethod("projectNative",int[].class);nativeMethod.setAccessible(true);
        controls(present);
        int cases=0;
        caseCheck(new Fixture(null,"x",-1),present,cases++);
        caseCheck(new Fixture(new ArrayList<>(),null,0),present,cases++);
        for(int n:new int[]{0,1,2,10,99,100,101,127,128,129,256,512,999,1000,1001})
            for(int density:new int[]{1,8,100,3000})
                for(int flags:new int[]{-1,0,0x55,0x7ff})caseCheck(create(n,4096,density,flags,true),present,cases++);
        for(int n:new int[]{100,101,128,200,512,1000})for(int overlap:new int[]{1,3,100,10000})caseCheck(unique(n,overlap),present,cases++);
        // Same object identity, same start tie, surrogate interior, allowed flags 0.
        var tie=new ArrayList<TLRPC.MessageEntity>();
        TLRPC.MessageEntity same=entity(9,0,3);tie.add(same);tie.add(same);tie.add(entity(7,0,2));tie.add(entity(9,1,2));
        caseCheck(new Fixture(tie,"\ud83d\udc31x",0),present,cases++);
        var cap=new ArrayList<TLRPC.MessageEntity>();cap.add(entity(9,0,3000));
        for(int i=0;i<999;i++)cap.add(entity(3,1+2*i,1));
        caseCheck(new Fixture(cap,"x".repeat(3000),-1),present,cases++);
        int count=Integer.parseInt(args[2]);
        for(int i=0;i<count;i++){
            int n=random.nextInt(1001),len=1+random.nextInt(4096);
            caseCheck(create(n,len,1+random.nextInt(len),random.nextInt(6)==0?0:random.nextInt(),true),present,cases++);
        }
        System.out.println(args[1]+" QA="+BuildConfig.YUMI_CORE_QA_EXPERIMENT+" cases="+cases+" assertions="+checks);
        if(args.length>3 && args[3].equals("benchmark")){
            bench("100",100,512);bench("128",128,512);bench("256",256,256);bench("512",512,128);bench("1000",1000,64);
            System.out.println("Host checksum="+sink);
        }
    }
}
