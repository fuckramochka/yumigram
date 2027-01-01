package org.telegram.messenger;
import java.lang.reflect.*;
import java.util.*;
import org.telegram.tlgen.*;
import org.telegram.messenger.support.LongSparseIntArray;

public final class DialogSortBridgeTest {
    static Random rng=new Random(0x52445335L);
    static long checks;
    static volatile long sink;
    static Method nativeMethod;
    static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static int[] nativeProject(long[] keys,boolean filter){
        try{return (int[])nativeMethod.invoke(null,keys,filter);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    record Fixture(ArrayList<TLGen_Dialog> rows,MediaDataController media,DialogFilter filter){}
    static Fixture create(int n,int distribution){
        var rows=new ArrayList<TLGen_Dialog>(n);
        var media=new MediaDataController();
        var filter=new DialogFilter();
        for(int i=0;i<n;i++){
            TLGen_Dialog d=i%71==0?new TLGen_Dialog_dialogFolder():new TLGen_Dialog();
            d.id=i%2==0?i+100:-i-100;
            d.pinned=i%17==0;
            d.pinnedNum=i%67==0?Integer.MIN_VALUE:i%11;
            d.last_message_date=distribution==3?rng.nextInt(12):rng.nextInt(1_000_000);
            if(i%19==0)d.last_message_date=i%2==0?Long.MIN_VALUE:Long.MAX_VALUE;
            if(i%5==0){
                TLGen_DraftMessage draft=new TLGen_DraftMessage();
                draft.date=i%101==0?Long.MAX_VALUE:rng.nextInt(1_000_000);
                media.putDraft(d.id,0,draft);
            }
            if(i%13==0)filter.pinnedDialogs.put(d.id,i%53==0?Integer.MIN_VALUE:(i%21)-10);
            rows.add(d);
        }
        if(distribution==0)Collections.shuffle(rows,rng);
        else if(distribution==1)new LegacyMessagesController(media,filter).run(rows,false);
        else if(distribution==2){new LegacyMessagesController(media,filter).run(rows,false);Collections.reverse(rows);}
        else if(distribution==3)Collections.shuffle(rows,rng);
        else{
            new LegacyMessagesController(media,filter).run(rows,false);
            for(int i=0;i<Math.max(1,n/100);i++)if(n>1)Collections.swap(rows,rng.nextInt(n),rng.nextInt(n));
        }
        return new Fixture(rows,media,filter);
    }
    static boolean same(ArrayList<TLGen_Dialog>a,ArrayList<TLGen_Dialog>b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<a.size();i++)if(a.get(i)!=b.get(i))return false;
        return true;
    }
    static DialogSortRustBridge.KeySource source(Fixture f){
        return new DialogSortRustBridge.KeySource(){
            public int filteredPin(TLGen_Dialog d){return f.filter.pinnedDialogs.get(d.id,Integer.MIN_VALUE);}
            public long date(TLGen_Dialog d){return DialogObject.getLastMessageOrDraftDate(d,f.media.getDraft(d.id,0));}
        };
    }
    static long[] keys(Fixture f,boolean filter){
        var src=source(f);
        long[] keys=new long[2*f.rows.size()];
        for(int i=0;i<f.rows.size();i++){
            TLGen_Dialog d=f.rows.get(i);
            int pin=filter?src.filteredPin(d):d.pinnedNum;
            boolean pinned=filter?pin!=Integer.MIN_VALUE:d.pinned;
            keys[2*i]=(d instanceof TLGen_Dialog_dialogFolder?0:2)+(pinned?0:1);
            keys[2*i+1]=pinned?pin:src.date(d);
        }
        return keys;
    }
    static void caseCheck(Fixture f,boolean filter,boolean present,int id){
        var old=new ArrayList<>(f.rows);var actual=new ArrayList<>(f.rows);var control=new ArrayList<>(f.rows);
        new LegacyMessagesController(f.media,f.filter).run(old,filter);
        new MessagesController(f.media,f.filter).run(actual,filter);
        new ControlMessagesController(f.media,f.filter).run(control,filter);
        check(same(old,actual),"actual source order "+id);
        check(same(old,control),"Java control order "+id);
        long[] keys=keys(f,filter);
        int[] java=JavaDialogSortControl.project(keys,filter);
        check(DialogSortRustBridge.verify(keys,filter,java),"Java primitive exact permutation");
        for(int i=0;i<java.length;i++)check(f.rows.get(java[i])==old.get(i),"Java index stable identity");
        if(present){
            int[] wire=nativeProject(keys,filter);
            check(Arrays.equals(java,wire),"Rust permutation exact "+id);
        }
    }
    static void controls(boolean present)throws Exception{
        Fixture f=create(2048,0);
        var original=new ArrayList<>(f.rows);
        var keySource=source(f);
        int[] calls={0};
        DialogSortRustBridge.Projector malformed=(k,filter)->{calls[0]++;return new int[]{0};};
        check(!DialogSortRustBridge.trySort(f.rows,false,keySource,()->true,malformed)&&same(f.rows,original),"invalid response atomic");
        check(calls[0]==(BuildConfig.YUMI_CORE_QA_EXPERIMENT?1:0),"QA guard and random selection");
        check(!DialogSortRustBridge.trySort(f.rows,false,keySource,()->false,malformed)&&same(f.rows,original),"stale owner");
        check(!DialogSortRustBridge.trySort(f.rows,false,keySource,()->true,(k,filter)->{throw new UnsatisfiedLinkError("fixture");}),"linkage fallback");
        var sorted=new ArrayList<>(original);new LegacyMessagesController(f.media,f.filter).run(sorted,false);
        int before=calls[0];
        check(!DialogSortRustBridge.trySort(sorted,false,keySource,()->true,malformed)&&calls[0]==before,"sorted legacy heuristic");
        Collections.reverse(sorted);
        check(!DialogSortRustBridge.trySort(sorted,false,keySource,()->true,malformed)&&calls[0]==before,"reverse legacy heuristic");
        var wrong=new ArrayList<>(original);
        TLGen_Dialog target=wrong.get(100);
        long oldDate=target.last_message_date;
        boolean oldPinned=target.pinned;
        check(!DialogSortRustBridge.trySort(wrong,false,keySource,()->true,(k,mode)->{
            target.pinned=!target.pinned;
            target.last_message_date=42;
            return JavaDialogSortControl.project(k,mode);
        })&&same(wrong,original),"stale key fallback");
        target.pinned=oldPinned;target.last_message_date=oldDate;
        var changed=new ArrayList<>(original);
        check(!DialogSortRustBridge.trySort(changed,false,keySource,()->true,(k,mode)->{
            Collections.swap(changed,10,11);
            return JavaDialogSortControl.project(k,mode);
        }),"stale list reference");
        var candidate=new ArrayList<>(original);
        var iterator=candidate.iterator();
        boolean sortedCandidate=DialogSortRustBridge.trySort(candidate,false,keySource,()->true,JavaDialogSortControl::project);
        check(sortedCandidate==BuildConfig.YUMI_CORE_QA_EXPERIMENT,"successful explicit QA");
        if(sortedCandidate){
            try{iterator.next();throw new AssertionError("iterator should invalidate");}
            catch(ConcurrentModificationException expected){checks++;}
        }
        var duplicateKeys=new long[]{0,0,0,0,3,1};
        check(!DialogSortRustBridge.verify(duplicateKeys,false,new int[]{1,0,2}),"unstable tie rejected");
        check(!DialogSortRustBridge.verify(duplicateKeys,false,new int[]{0,0,2}),"duplicate index rejected");
        check(!DialogSortRustBridge.verify(duplicateKeys,false,new int[]{0,1,3}),"invalid index rejected");
        check(!DialogSortRustBridge.verify(duplicateKeys,false,new int[]{2,0,1}),"wrong order rejected");
        check((nativeProject(keys(f,false),false)!=null)==present,"native presence gate");
        check(nativeProject(new long[]{0},false)==null,"native shape cap");
        check(nativeProject(new long[40002],false)==null,"native count cap");
        if(present){
            check(nativeProject(new long[]{4,0},false)==null,"native invalid tier");
            check(nativeProject(new long[]{0,Long.MAX_VALUE},false)==null,"native invalid pin");
            check(Arrays.equals(nativeProject(new long[]{3,Long.MIN_VALUE,3,Long.MAX_VALUE,3,Long.MAX_VALUE},false),new int[]{1,2,0}),"native signed and stable");
        }
        var off=new ArrayList<>(original);
        Thread t=new Thread(()->new MessagesController(f.media,f.filter).run(off,false));
        t.start();t.join();
        var expected=new ArrayList<>(original);new LegacyMessagesController(f.media,f.filter).run(expected,false);
        check(same(off,expected),"off-main legacy");
    }
    static long work(int mode,Fixture f,boolean filter,int count){
        long value=0;
        var old=new LegacyMessagesController(f.media,f.filter);
        var actual=new MessagesController(f.media,f.filter);
        var control=new ControlMessagesController(f.media,f.filter);
        for(int i=0;i<count;i++){
            var rows=new ArrayList<>(f.rows);
            if(mode==0)old.run(rows,filter);else if(mode==1)actual.run(rows,filter);else control.run(rows,filter);
            value+=rows.get(i%rows.size()).id;
        }
        sink=value;return value;
    }
    static void bench(String label,Fixture f,boolean filter,int count){
        for(int j=0;j<4;j++)for(int m=0;m<3;m++)work(m,f,filter,count);
        int rounds=11;double[][] obs=new double[3][rounds];
        for(int j=0;j<rounds;j++)for(int step=0;step<3;step++){
            int m=(j+step)%3;long t=System.nanoTime();work(m,f,filter,count);obs[m][j]=(System.nanoTime()-t)/(double)count;
        }
        var bean=java.lang.management.ManagementFactory.getThreadMXBean();
        var allocated=bean instanceof com.sun.management.ThreadMXBean a && a.isThreadAllocatedMemorySupported()? a:null;
        if(allocated!=null&&!allocated.isThreadAllocatedMemoryEnabled())allocated.setThreadAllocatedMemoryEnabled(true);
        long tid=Thread.currentThread().getId();
        for(int m=0;m<3;m++){
            Arrays.sort(obs[m]);long readBefore=f.media.reads;
            long before=allocated==null?0:allocated.getThreadAllocatedBytes(tid);
            work(m,f,filter,count);
            long after=allocated==null?0:allocated.getThreadAllocatedBytes(tid);
            String name=m==0?"legacy":m==1?"rust-jni-qa-owner":"java-key-sort";
            System.out.printf(Locale.ROOT,"%s %-18s median %.2f us p95 %.2f us draft reads/call %.1f Java allocated %.1f bytes/call (native excluded)%n",
                label,name,obs[m][rounds/2]/1000,obs[m][rounds-1]/1000,(f.media.reads-readBefore)/(double)count,(after-before)/(double)count);
        }
    }
    public static void main(String[] args)throws Exception{
        android.os.Looper.getMainLooper();System.load(args[0]);boolean present=args[1].equals("present");
        nativeMethod=DialogSortRustBridge.class.getDeclaredMethod("projectNative",long[].class,boolean.class);nativeMethod.setAccessible(true);
        controls(present);
        int cases=0;
        for(int n:new int[]{0,1,2,10,255,1023,1024,1025,2048,4096,10000,20000})
            for(int d=0;d<5;d++)for(boolean filter:new boolean[]{false,true})caseCheck(create(n,d),filter,present,cases++);
        // Duplicate object identities and equal keys must keep their original slots.
        Fixture same=create(2048,3);
        for(int i=0;i<same.rows.size();i+=17)same.rows.set(i,same.rows.get((i+1)%same.rows.size()));
        caseCheck(same,false,present,cases++);
        caseCheck(same,true,present,cases++);
        int count=Integer.parseInt(args[2]);
        for(int i=0;i<count;i++)caseCheck(create(rng.nextInt(5000),rng.nextInt(5)),rng.nextBoolean(),present,cases++);
        System.out.println(args[1]+" QA="+BuildConfig.YUMI_CORE_QA_EXPERIMENT+" cases="+cases+" assertions="+checks);
        if(args.length>3&&args[3].equals("benchmark")){
            bench("random-1024",create(1024,0),false,128);
            bench("random-5000",create(5000,0),false,40);
            bench("random-10000",create(10000,0),false,16);
            bench("filter-random-10000",create(10000,0),true,16);
            bench("already-sorted-10000",create(10000,1),false,32);
            bench("near-sorted-10000",create(10000,4),false,32);
            bench("reversed-10000",create(10000,2),false,32);
            bench("tie-heavy-10000",create(10000,3),false,16);
            System.out.println("Host checksum="+sink);
        }
    }
}
