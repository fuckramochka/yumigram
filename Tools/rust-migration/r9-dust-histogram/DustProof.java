package org.telegram.ui.Components;

import java.util.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

public final class DustProof {
    record Result(int count,int[] edges) {}
    static native int nativeHistogram(int[] pixels,int w,int h,int step,int[] edges);
    static long checks;
    static volatile Object sink;

    static Result analyze(int[] px,int w,int h,int step) {
        var result=VoiceDustQuantiles.analyze(px,w,h,step);
        return new Result(result.count(),result.edges());
    }
    static Result nativeAnalyze(int[] px,int w,int h,int step){
        int[] edges=new int[8];int cand=nativeHistogram(px,w,h,step,edges);
        if(cand<0)throw new AssertionError("native unavailable");
        return new Result(cand,cand==0?null:edges);
    }
    static int[] fixture(int w,int h,int p,long seed){
        var r=new Random(seed);int[] px=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            double dx=(x+.5)/w-.5,dy=(y+.5)/h-.5;
            int c=switch(p){
                case 0->0;case 1->0xff123456;case 2->((x+y)&1)==0?0x18000000:0x19ffffff;
                case 3->dx*dx+dy*dy<.18?0xff009fe8:0;
                case 4->dx*dx+dy*dy<.18?0xff000000|r.nextInt(1<<24):0;
                case 5->r.nextInt();default->r.nextInt(8)==0?0x19abcdef:0;
            };
            px[y*w+x]=c;
        }
        return px;
    }
    static void compare(Result a,Result b){
        if(a.count!=b.count||!Arrays.equals(a.edges,b.edges))throw new AssertionError("quantile/count mismatch");
        checks+=a.count==0?1:9;
    }
    static void parity(){
        Random r=new Random(1593);
        for(int i=0;i<3000;i++){
            int w=1+r.nextInt(128),h=1+r.nextInt(128),step=1+r.nextInt(10);
            int[] px=fixture(w,h,i%7,r.nextLong());
            Result a=DustLegacy.analyze(px,w,h,step);
            compare(a,analyze(px,w,h,step));compare(a,nativeAnalyze(px,w,h,step));
        }
        for(int side:new int[]{144,288,432,576})for(int p=0;p<7;p++){
            int step=Math.max(1,side/144);
            int[] px=fixture(side,side,p,p);
            Result a=DustLegacy.analyze(px,side,side,step);
            compare(a,analyze(px,side,side,step));compare(a,nativeAnalyze(px,side,side,step));
        }
        for(int n=1;n<=512;n++){
            int[] px=new int[n];
            for(int i=0;i<n;i++)px[i]=0xff000000|((i&255)*0x10101);
            Result a=DustLegacy.analyze(px,n,1,1);
            compare(a,analyze(px,n,1,1));compare(a,nativeAnalyze(px,n,1,1));
        }
        System.out.println("PASS "+checks+" actual luminance edge/count comparisons");
    }
    @SuppressWarnings("deprecation")
    static void timing(){
        ThreadMXBean bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();bean.setThreadAllocatedMemoryEnabled(true);
        long id=Thread.currentThread().getId();Random r=new Random(99);
        for(int side:new int[]{144,288,432,576}){
            int step=Math.max(1,Math.round(side/144f*.75f));int[][] corpus=new int[8][];
            for(int i=0;i<8;i++)corpus[i]=fixture(side,side,new int[]{3,4,3,4,5,6,4,3}[i],i);
            long[][] elapsed=new long[3][301],allocation=new long[3][301];int[] order={0,1,2};
            for(int i=-200;i<301;i++){
                int[] px=corpus[Math.floorMod(i,8)];
                for(int j=2;j>0;j--){int k=r.nextInt(j+1),t=order[k];order[k]=order[j];order[j]=t;}
                for(int m:order){
                    long before=bean.getThreadAllocatedBytes(id),st=System.nanoTime();
                    sink=switch(m){case 0->DustLegacy.analyze(px,side,side,step);case 1->analyze(px,side,side,step);default->nativeAnalyze(px,side,side,step);};
                    long d=System.nanoTime()-st,alloc=bean.getThreadAllocatedBytes(id)-before;
                    if(i>=0){elapsed[m][i]=d;allocation[m][i]=alloc;}
                }
            }
            for(int m=0;m<3;m++){
                Arrays.sort(elapsed[m]);Arrays.sort(allocation[m]);
                System.out.printf(Locale.ROOT,"size=%d step=%d backend=%d median_ms=%.4f p95_ms=%.4f alloc_bytes=%d%n",
                    side,step,m,elapsed[m][150]/1e6,elapsed[m][285]/1e6,allocation[m][150]);
            }
        }
    }
    public static void main(String[]args){System.load(args[0]);if(args.length==1)parity();else timing();}
}
