package org.telegram.ui.Components.Paint.Views;
import java.util.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

public final class StickerBoundaryProof {
    static long checks;
    static volatile Object sink;

    static int[] mask(int w,int h,int pattern,long seed){
        var random=new Random(seed);
        var px=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            double dx=x/(double)w-.5,dy=y/(double)h-.5;
            boolean on=switch(pattern){
                case 0->false;case 1->true;
                case 2->dx*dx+dy*dy<.13;
                case 3->((x*7+y*13)&31)<13;
                case 4->x==0||y==0||x==w-1||y==h-1;
                case 5->y%7==0&&x%9==0;
                case 6->random.nextBoolean();
                default->random.nextInt(20)<5||dx*dx+dy*dy<.05;
            };
            if(on){int c=random.nextInt();px[y*w+x]=c==0?1:c;}
        }
        return px;
    }

    static void compare(int[] px,int w,int h,float scale){
        var old=StickerBoundaryLegacy.scan(px,w,h,scale);
        int[] direct=new int[(w+h)*2],nativeOut=direct.clone();
        StickerMaskBoundary.scanJava(px,w,h,direct);
        if(!StickerMaskBoundary.nativeScan(px,w,h,nativeOut))throw new AssertionError("native declined");
        if(!Arrays.equals(direct,nativeOut))throw new AssertionError("native integer boundaries");
        var directOwner=StickerBoundaryCurrent.scan(px,w,h,scale,false);
        var nativeOwner=StickerBoundaryCurrent.scan(px,w,h,scale,true);
        if(!old.equals(directOwner)||!old.equals(nativeOwner))throw new AssertionError("actual owner points mismatch "+w+" x "+h+" scale "+scale);
        checks+=2;
        checks+=direct.length;
        for(var list:old)checks+=list.size();
    }

    static void parity(){
        // Exhaust small masks, including cross-row predecessor/successor.
        for(int w=2;w<=4;w++)for(int h=2;h<=4;h++){
            int count=w*h;
            if(count>12)continue;
            for(int bits=0;bits<(1<<count);bits++){
                int[] pixels=new int[count];for(int i=0;i<count;i++)if((bits&(1<<i))!=0)pixels[i]=1;
                compare(pixels,w,h,1f);
            }
        }
        Random r=new Random(27121);
        for(int i=0;i<2048;i++){
            int w=2+r.nextInt(127),h=2+r.nextInt(127);
            compare(mask(w,h,i%8,r.nextLong()),w,h,new float[]{.1f,.6f,1,1.3f,4f}[i%5]);
        }
        for(int side:new int[]{384,512})for(int pattern=0;pattern<8;pattern++)
            compare(mask(side,side,pattern,pattern+5),side,side,1.37f);
        for(int[] dims:new int[][]{{1,1},{1,100},{100,1},{513,4},{4,513}}){
            int w=dims[0],h=dims[1],px[]=mask(w,h,7,w);
            var old=StickerBoundaryLegacy.scan(px,w,h,.62f);
            if(!old.equals(StickerBoundaryCurrent.scan(px,w,h,.62f,true)))throw new AssertionError("unusual dimensions fallback");
            checks++;
        }
        int[] untouched=new int[16];Arrays.fill(untouched,42);
        if(StickerMaskBoundary.nativeScan(new int[16],4,4,new int[15])
            ||StickerMaskBoundary.nativeScan(new int[16],1,16,untouched)
            ||StickerMaskBoundary.nativeScan(null,4,4,untouched))throw new AssertionError("bad JNI shape");
        for(int x:untouched){if(x!=42)throw new AssertionError("bad request changed output");checks++;}
        System.out.printf(Locale.ROOT,"PASS %,d exact old final points and native/direct integer endpoints%n",checks);
    }

    @SuppressWarnings("deprecation")
    static void timing(){
        ThreadMXBean bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();bean.setThreadAllocatedMemoryEnabled(true);
        long id=Thread.currentThread().getId();
        Random random=new Random(81);
        for(int side:new int[]{384,512}){
            int[][] masks=new int[8][];
            // Mostly plausible silhouette masks and a few multi-component cases.
            for(int i=0;i<8;i++)masks[i]=mask(side,side,new int[]{2,2,4,5,2,7,6,3}[i],i);
            long[][] elapsed=new long[3][201],alloc=new long[3][201];
            int[] order={0,1,2};
            for(int sample=-100;sample<201;sample++){
                int[] px=masks[Math.floorMod(sample,masks.length)];
                for(int j=2;j>0;j--){int k=random.nextInt(j+1),v=order[k];order[k]=order[j];order[j]=v;}
                for(int backend:order){
                    long before=bean.getThreadAllocatedBytes(id),st=System.nanoTime();
                    if(backend==0)sink=StickerBoundaryLegacy.scan(px,side,side,1.37f);
                    else sink=StickerBoundaryCurrent.scan(px,side,side,1.37f,backend==2);
                    long dt=System.nanoTime()-st,bytes=bean.getThreadAllocatedBytes(id)-before;
                    if(sample>=0){elapsed[backend][sample]=dt;alloc[backend][sample]=bytes;}
                }
            }
            for(int m=0;m<3;m++){
                Arrays.sort(elapsed[m]);Arrays.sort(alloc[m]);
                System.out.printf(Locale.ROOT,"size=%d mode=%d median_ms=%.4f p95_ms=%.4f allocation_bytes=%d%n",
                    side,m,elapsed[m][100]/1e6,elapsed[m][190]/1e6,alloc[m][100]);
            }
        }
    }
    static void fallback(boolean trap){
        for(int[] dims:new int[][]{{1,1},{4,4},{128,384},{384,384},{512,512},{513,513}}){
            int w=dims[0],h=dims[1];int[] px=mask(w,h,7,w);
            for(boolean qa:new boolean[]{false,true}){
                if(trap&&qa&&w>=2&&h>=2&&w<=512&&h<=512&&w*h>=384*384)continue; // would legitimately call trap
                var old=StickerBoundaryLegacy.scan(px,w,h,1.37f);
                if(!old.equals(StickerBoundaryCurrent.scan(px,w,h,1.37f,qa)))throw new AssertionError("fallback wrong");
                checks++;
            }
        }
        System.out.println("PASS "+checks+" actual owner fallback/default/tiny-mask cases");
    }
    public static void main(String[]args){
        if(args.length==0){fallback(false);return;}
        System.load(args[0]);if(args.length==1)parity();else if(args[1].equals("fallback"))fallback(false);else if(args[1].equals("trap"))fallback(true);else timing();
    }
}
