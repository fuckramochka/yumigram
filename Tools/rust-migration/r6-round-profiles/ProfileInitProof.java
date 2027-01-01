package org.telegram.utils.roundvideo;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.*;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;

public final class ProfileInitProof {
    static volatile Object sink;
    static volatile int fsink;
    static long checks;

    static void exact(float[] a,float[] b){
        if(a.length!=b.length)throw new AssertionError("length");
        for(int i=0;i<a.length;i++){
            if(Float.floatToRawIntBits(a[i])!=Float.floatToRawIntBits(b[i]))throw new AssertionError("float mismatch");
            checks++;
        }
    }

    static void parity() throws Exception {
        // The old values are the oracle. Candidate first initialization is a
        // true racing first access from eight JVM threads.
        float[][] expected=new float[4][];
        for(int i=0;i<4;i++)expected[i]=RoundVideoShapesBaseline.profile(i);
        ExecutorService pool=Executors.newFixedThreadPool(8);
        var enter=new CyclicBarrier(8);
        var jobs=new java.util.ArrayList<Future<float[][]>>();
        try{
            for(int t=0;t<8;t++){
                final int first=t%4; jobs.add(pool.submit(()->{
                    enter.await(15,TimeUnit.SECONDS);
                    float[][] values=new float[4][];
                    for(int j=0;j<4;j++){int s=(first+j)%4;values[s]=RoundVideoShapes.profile(s);}
                    return values;
                }));
            }
            float[][] owner=jobs.get(0).get(30,TimeUnit.SECONDS);
            for(var job:jobs){
                var values=job.get(30,TimeUnit.SECONDS);
                for(int i=0;i<4;i++){
                    if(values[i]!=owner[i])throw new AssertionError("duplicate profile publication");
                    exact(expected[i],values[i]);
                }
            }
        }finally{pool.shutdownNow();}
        for(int i=0;i<4;i++){
            exact(expected[i],RoundVideoShapes.profile(i));
            for(int k=0;k<512;k++){
                if(Float.floatToRawIntBits(RoundVideoShapesBaseline.radius(i,k))!=Float.floatToRawIntBits(RoundVideoShapes.radius(i,k))
                        ||Float.floatToRawIntBits(RoundVideoShapesBaseline.cos(k))!=Float.floatToRawIntBits(RoundVideoShapes.cos(k))
                        ||Float.floatToRawIntBits(RoundVideoShapesBaseline.sin(k))!=Float.floatToRawIntBits(RoundVideoShapes.sin(k)))throw new AssertionError("direct radius or trig");
                checks+=3;
            }
        }
        for(int shape:new int[]{-1,4,77}){
            try{RoundVideoShapes.profile(shape);throw new AssertionError("invalid shape accepted");}
            catch(ArrayIndexOutOfBoundsException valid){}
        }
        float[] a=new float[1024],b=new float[1024],weights=new float[4];Random r=new Random(9903);
        for(int j=0;j<800;j++){
            if(j<400){Arrays.fill(weights,0);weights[j%4]=1;}
            else {float sum=0;for(int i=0;i<4;i++){weights[i]=r.nextFloat();sum+=weights[i];}for(int i=0;i<4;i++)weights[i]/=sum;}
            float x=r.nextFloat()*999,y=r.nextFloat()*999,size=10+r.nextFloat()*1000;
            RoundVideoShapesBaseline.contour(weights,x,y,size,a);
            RoundVideoShapes.contour(weights,x,y,size,b);
            exact(a,b);
            for(int k=0;k<512;k++){
                if(Float.floatToRawIntBits(RoundVideoShapesBaseline.mixedRadius(weights,k))
                        !=Float.floatToRawIntBits(RoundVideoShapes.mixedRadius(weights,k)))throw new AssertionError("mixed radius");
                checks++;
            }
        }
        System.out.printf(Locale.ROOT,"PASS %,d raw-bit profiles and contours, eight-thread first access and shared identities%n",checks);
    }

    @SuppressWarnings("deprecation") // also supports JDK 17 Thread.getId.
    static void cold(String backend,int shape){
        // Preparation and management bean initialization is outside timing.
        float[] weights=new float[4],out=new float[1024];if(shape<4)weights[shape]=1;else Arrays.fill(weights,.25f);
        ThreadMXBean bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();
        if(!bean.isThreadAllocatedMemorySupported())throw new AssertionError("allocation counter unavailable");
        bean.setThreadAllocatedMemoryEnabled(true);
        long id=Thread.currentThread().getId(),allocated=bean.getThreadAllocatedBytes(id);
        long start=System.nanoTime();
        if(backend.equals("old"))RoundVideoShapesBaseline.contour(weights,0,0,100,out);
        else RoundVideoShapes.contour(weights,0,0,100,out);
        long elapsed=System.nanoTime()-start, bytes=bean.getThreadAllocatedBytes(id)-allocated;
        sink=out;
        System.out.printf(Locale.ROOT,"backend=%s shape=%d first_contour_ms=%.3f allocated_bytes=%d%n",backend,shape,elapsed/1e6,bytes);
    }

    static void warm(){
        float[] weights=new float[4],out=new float[1024];
        long[][] times=new long[2][5001];Random order=new Random(8014);
        // All shapes already initialized before timing running renderer.
        for(int i=0;i<4;i++){RoundVideoShapesBaseline.profile(i);RoundVideoShapes.profile(i);}
        for(int j=-5000;j<5001;j++){
            int shape=Math.floorMod(j,5);
            if(shape<4){Arrays.fill(weights,0);weights[shape]=1;}else Arrays.fill(weights,.25f);
            int first=order.nextBoolean()?0:1;
            for(int n=0;n<2;n++){
                int m=first^n;long start=System.nanoTime();
                if(m==0)RoundVideoShapesBaseline.contour(weights,100,150,300,out);
                else RoundVideoShapes.contour(weights,100,150,300,out);
                long t=System.nanoTime()-start;
                fsink^=Float.floatToRawIntBits(out[Math.floorMod(j,1024)]);
                if(j>=0)times[m][j]=t;
            }
        }
        for(int m=0;m<2;m++){Arrays.sort(times[m]);System.out.printf(Locale.ROOT,"backend=%s warm_contour_median_us=%.3f p95_us=%.3f%n",
            m==0?"old":"lazy",times[m][2500]/1e3,times[m][4750]/1e3);}
    }
    public static void main(String[]args)throws Exception{
        if(args.length==0)parity();else if(args.length==1)warm();else cold(args[0],Integer.parseInt(args[1]));
    }
}
