package org.telegram.utils.roundvideo;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

public final class RoundInsetProof {
    private static long checks;
    private static volatile int sink;
    record Frame(float[] edge,float cx,float cy,float inset) {}

    static Frame frame(int pattern,int id) {
        Random r=new Random(id*173L+1371);
        float size=24+r.nextFloat()*1000;
        float cx=(r.nextFloat()-.5f)*2000,cy=(r.nextFloat()-.5f)*2000;
        float inset=switch(id%5){case 0->.4f;case 1->1.5f;case 2->size*.035f;case 3->size*.12f;default->size*.49f;};
        float[] weights=new float[4];
        if(pattern<4)weights[pattern]=1f;
        else if(pattern==4){float t=r.nextFloat();weights[0]=t;weights[1]=1f-t;}
        else {float sum=0;for(int i=0;i<4;i++){weights[i]=r.nextFloat();sum+=weights[i];}
            for(int i=0;i<4;i++)weights[i]/=sum;}
        float[] edge=new float[1024];
        RoundVideoShapes.contour(weights,cx,cy,size,edge);
        if(pattern==6){ // synthetic radial deformation, outside ordinary morph but still finite
            for(int i=0;i<512;i++){float scale=.5f+r.nextFloat();edge[i*2]=cx+(edge[i*2]-cx)*scale;edge[i*2+1]=cy+(edge[i*2+1]-cy)*scale;}
        } else if(pattern==7){ // degenerate center rays and duplicate segments
            for(int i=0;i<512;i+=7){edge[i*2]=cx;edge[i*2+1]=cy;}
        }
        return new Frame(edge,cx,cy,inset);
    }

    static void exact(float[] a,float[] b,String context) {
        for(int i=0;i<a.length;i++){
            if(Float.floatToRawIntBits(a[i])!=Float.floatToRawIntBits(b[i]))throw new AssertionError(context+" at "+i+": "+a[i]+" vs "+b[i]);
            checks++;
        }
    }

    static void parity(){
        float[] a=new float[1024],b=new float[1024],legacyScratch=new float[1024],scratch=new float[1024],rays=new float[1536];
        var worker=new RoundVideoInsetKernel();
        for(int pattern=0;pattern<8;pattern++)for(int i=0;i<128;i++){
            Frame f=frame(pattern,i);
            RoundInsetLegacy.offsetInwards(f.edge,f.cx,f.cy,f.inset,legacyScratch,a);
            if(!worker.tryOffset(f.edge,f.cx,f.cy,f.inset,scratch,b))throw new AssertionError("native path declined "+pattern+" "+i);
            exact(legacyScratch,scratch,"prepared scratch");
            exact(a,b,"native offset "+pattern+" "+i);
        }
        Arrays.fill(b,42f);Arrays.fill(a,42f);
        var frame=frame(1,100);
        RoundVideoInsetKernel.prepare(frame.edge,frame.cx,frame.cy,frame.inset,scratch,rays);
        if(RoundVideoInsetKernel.nativeProject(frame.edge,scratch,new float[1535],frame.cx,frame.cy,frame.inset,b))throw new AssertionError("wrong shape");
        rays[1]=Float.NaN;
        if(RoundVideoInsetKernel.nativeProject(frame.edge,scratch,rays,frame.cx,frame.cy,frame.inset,b))throw new AssertionError("NaN accepted");
        rays[1]=Float.MAX_VALUE;
        if(RoundVideoInsetKernel.nativeProject(frame.edge,scratch,rays,frame.cx,frame.cy,frame.inset,b))throw new AssertionError("oversized ray accepted");
        exact(a,b,"native rejection untouched");
        System.out.printf(Locale.ROOT,"PASS %,d raw-bit actual RoundVideo shape/scratch/output comparisons%n",checks);
    }

    static void fallback() throws ReflectiveOperationException {
        var worker=new RoundVideoInsetKernel();Frame f=frame(1,123);
        float[] expected=new float[1024],out=new float[1024],scratch=new float[1024],legacyScratch=new float[1024];
        Arrays.fill(out,42f);Arrays.fill(expected,42f);
        var unavailable=worker.getClass().getDeclaredField("unavailable");unavailable.setAccessible(true);
        var packed=worker.getClass().getDeclaredField("rays");packed.setAccessible(true);
        if(worker.tryOffset(f.edge,f.cx,f.cy,f.inset,new float[1023],out)||packed.get(worker)!=null||unavailable.getBoolean(worker))
            throw new AssertionError("shape rejection allocated or retired");
        if(worker.tryOffset(f.edge,f.cx,f.cy,f.inset,scratch,out)||!unavailable.getBoolean(worker))
            throw new AssertionError("missing capability not retired");
        exact(expected,out,"rejected unchanged");
        Arrays.fill(scratch,17f);Arrays.fill(legacyScratch,17f);
        if(worker.tryOffset(f.edge,f.cx,f.cy,f.inset,scratch,out))throw new AssertionError("native retried");
        exact(scratch,legacyScratch,"no repeated preparation");
        RoundInsetLegacy.offsetInwards(f.edge,f.cx,f.cy,f.inset,scratch,out);
        RoundInsetLegacy.offsetInwards(f.edge,f.cx,f.cy,f.inset,legacyScratch,expected);
        exact(out,expected,"original fallback");
        System.out.println("PASS "+checks+" missing/incompatible/retired fallback checks");
    }
    static void timing(){
        Frame[] frames=new Frame[128];
        for(int i=0;i<frames.length;i++)frames[i]=frame(i%6,i);
        long[][] times=new long[2][301];
        float[] a=new float[1024],scratch=new float[1024],rays=new float[1536];
        Random order=new Random(9001);
        var worker=new RoundVideoInsetKernel();
        for(int i=-800;i<301;i++){
            Frame f=frames[Math.floorMod(i,frames.length)];
            int first=order.nextBoolean()?0:1;
            for(int n=0;n<2;n++){
                int m=first^n;
                long start=System.nanoTime();
                if(m==0)RoundInsetLegacy.offsetInwards(f.edge,f.cx,f.cy,f.inset,scratch,a);
                else if(!worker.tryOffset(f.edge,f.cx,f.cy,f.inset,scratch,a))throw new AssertionError("native unavailable");
                long duration=System.nanoTime()-start;
                sink^=Float.floatToRawIntBits(a[Math.floorMod(i,1024)]);
                if(i>=0)times[m][i]=duration;
            }
        }
        for(int m=0;m<2;m++){Arrays.sort(times[m]);System.out.printf(Locale.ROOT,"%s median_ms=%.4f p95_ms=%.4f p99_ms=%.4f%n",
            m==0?"java_exact":"rust_with_java_prep_jni",times[m][150]/1e6,times[m][285]/1e6,times[m][298]/1e6);}
    }
    public static void main(String[] args)throws Exception{
        if(args.length==0){fallback();return;}
        System.load(args[0]);if(args.length==1)parity();else if(args[1].equals("fallback"))fallback();else timing();
    }
}
