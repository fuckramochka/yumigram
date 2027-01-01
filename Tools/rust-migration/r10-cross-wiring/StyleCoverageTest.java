package org.telegram.messenger;
import java.util.*;
import org.telegram.ui.Components.TextStyleSpan.TextStyleRun;
public class StyleCoverageTest {
    static final int MAGIC=0x53545931;static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    static TextStyleRun run(int start,int end,int flags){
        TextStyleRun t=new TextStyleRun();t.start=start;t.end=end;t.flags=flags;return t;
    }
    static int[] wire(List<Integer> v){return v.stream().mapToInt(i->i).toArray();}
    static int[] exact(ArrayList<TextStyleRun> source,int n){
        List<Integer> out=new ArrayList<>();out.add(MAGIC);out.add(0);
        int count=0,prev=-1,prevFlags=0;
        for(int x=0;x<n;x++){
            int flags=0;boolean has=false;
            for(TextStyleRun t:source)if(x>=t.start&&x<t.end){flags|=t.flags;has=true;}
            if(!has){prev=-1;continue;}
            if(prev==x&&prevFlags==flags){out.set(out.size()-3,x+1);prev=x+1;continue;}
            out.add(x);out.add(x+1);out.add(flags);out.add(-1);count++;prev=x+1;prevFlags=flags;
        }
        out.set(1,count);return wire(out);
    }
    public static void main(String[] args){
        ArrayList<TextStyleRun> sample=new ArrayList<>();
        for(int i=0;i<128;i++)sample.add(run(i*3,i*3+1,1));
        int[][] malformed={
            {MAGIC,0},
            {MAGIC,1,0,1,1,-1},
            {MAGIC,1,0,400,1,-1},
            {MAGIC,1,1,2,1,-1}
        };
        for(int[] w:malformed){
            check(TextStyleRustBridge.tryProject(sample,400,r->w)!=null);
            check(TextStyleRustBridgeCandidate.tryProject(sample,400,r->w)==null);
        }
        Random random=new Random(20019);
        for(int i=0;i<3000;i++){
            ArrayList<TextStyleRun> rows=new ArrayList<>();
            for(int q=0;q<128;q++){int s=random.nextInt(499);rows.add(run(s,s+1+random.nextInt(500-s),random.nextInt(16)));}
            rows.sort(Comparator.comparingInt(t->t.start));
            int[] good=exact(rows,500);
            check(TextStyleRustBridgeCandidate.tryProject(rows,500,r->good)!=null);
            // Remove the first run, change count accordingly: old decoder
            // accepted syntactically valid but incomplete output; candidate falls back.
            int[] bad=new int[good.length-4];bad[0]=MAGIC;bad[1]=good[1]-1;
            System.arraycopy(good,6,bad,2,good.length-6);
            check(TextStyleRustBridgeCandidate.tryProject(rows,500,r->bad)==null);
        }
        // Legacy cap status deliberately falls back, never changes resulting
        // display if the original owner also returns an empty result.
        check(TextStyleRustBridgeCandidate.tryProject(sample,400,r->new int[]{MAGIC,0})==null);
        System.out.println("PASS "+checks+" assertions; baseline accepted four malformed wire cases");
    }
}
