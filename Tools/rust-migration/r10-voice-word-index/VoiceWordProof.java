package org.telegram.ui.VoiceLive;

import java.util.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

public final class VoiceWordProof {
    static long checks;
    static volatile int sink;
    static volatile Object osink;
    record Words(float[] x,float[] top,float[] bottom,boolean[] eligible) {}

    static int oldFind(Words words,float margin,float x,float y){
        int best=-1;
        for(int i=0;i<words.x.length;i++){
            if(!words.eligible[i]||y<words.top[i]||y>words.bottom[i])continue;
            if(x>=words.x[i]-margin&&(best<0||words.x[i]>words.x[best]))best=i;
        }
        return best;
    }

    static VoiceDustWordIndex index(Words words,float margin){
        var result=new VoiceDustWordIndex(words.x.length,margin);
        for(int i=0;i<words.x.length;i++)if(words.eligible[i])result.add(i,words.x[i],words.top[i],words.bottom[i]);
        return result;
    }

    static Words words(int n,long seed,boolean pathological){
        Random r=new Random(seed);float[] x=new float[n],top=new float[n],bottom=new float[n];boolean[] eligible=new boolean[n];
        for(int i=0;i<n;i++){
            x[i]=(i%12)*32+r.nextFloat()*5;top[i]=(i/12)*22;bottom[i]=top[i]+22;eligible[i]=r.nextBoolean();
            if(pathological&&i%7==0)x[i]=new float[]{Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY,-0f,+0f,32f}[r.nextInt(6)];
            if(pathological&&i%13==0)top[i]=Float.NaN;
            if(pathological&&i%17==0)bottom[i]=Float.NaN;
        }
        return new Words(x,top,bottom,eligible);
    }

    static float[] triples(int n,long seed,boolean pathological){
        Random r=new Random(seed);float[] a=new float[n*3+12];
        for(int i=0;i<n;i++){
            a[i*3]=Float.intBitsToFloat(r.nextInt());
            a[i*3+1]=Float.intBitsToFloat(r.nextInt());
            a[i*3+2]=pathological&&i%3==0?Float.intBitsToFloat(r.nextInt()):i%7==0?0f:r.nextInt(500)*.01f;
        }
        Arrays.fill(a,n*3,a.length,42f);
        return a;
    }
    static void exact(float[] a,float[] b){for(int i=0;i<a.length;i++){
        if(Float.floatToRawIntBits(a[i])!=Float.floatToRawIntBits(b[i]))throw new AssertionError("sort payload/order mismatch "+i);
        checks++;
    }}

    static void parity(){
        Random r=new Random(1234);
        for(int n:new int[]{0,1,7,33,100,400}){
            for(int i=0;i<120;i++){
                Words w=words(n,r.nextLong(),true);float margin=i%3==0?0f:4f;
                VoiceDustWordIndex index=index(w,margin);
                for(int j=0;j<600;j++){
                    float x=j%11==0?Float.NaN:j%7==0?0:r.nextFloat()*500-40;
                    float y=j%13==0?Float.NaN:j%5==0?22f*(j%40):r.nextFloat()*800-40;
                    if(oldFind(w,margin,x,y)!=index.find(x,y))throw new AssertionError("word index mismatch");
                    checks++;
                }
            }
        }
        for(int n:new int[]{0,1,7,64,1000,1340}){
            for(int i=0;i<120;i++){
                var input=triples(n,r.nextLong(),true);var a=input.clone();var b=input.clone();var c=input.clone();var d=input.clone();
                VoiceSortLegacy.sort(a,n);VoiceDustTripletSort.sortJava(b,n);VoiceDustTripletSort.sort(d,n,true);if(!VoiceDustTripletSort.nativeSort(c,n))throw new AssertionError("native declined");
                exact(a,b);exact(a,c);exact(a,d);
            }
        }
        System.out.println("PASS "+checks+" exact lookup and stable raw-bit triple sort comparisons");
    }

    @SuppressWarnings("deprecation")
    static void timing(){
        var bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();bean.setThreadAllocatedMemoryEnabled(true);
        long id=Thread.currentThread().getId();Random r=new Random(919);
        for(int n:new int[]{100,250,400}){
            Words w=words(n,81,false);float[] qx=new float[1300],qy=new float[1300];
            for(int i=0;i<qx.length;i++){qx[i]=r.nextFloat()*400;qy[i]=(i/7)*(n/12*22f)/(qx.length/7f);}
            long[][] times=new long[2][301],bytes=new long[2][301];
            for(int i=-150;i<301;i++){
                int first=r.nextBoolean()?0:1;
                for(int j=0;j<2;j++){int mode=first^j;long ab=bean.getThreadAllocatedBytes(id),st=System.nanoTime();
                    if(mode==0)for(int k=0;k<qx.length;k++)sink^=oldFind(w,4,qx[k],qy[k]);
                    else{VoiceDustWordIndex index=index(w,4);for(int k=0;k<qx.length;k++)sink^=index.find(qx[k],qy[k]);}
                    long d=System.nanoTime()-st,a=bean.getThreadAllocatedBytes(id)-ab;
                    if(i>=0){times[mode][i]=d;bytes[mode][i]=a;}
                }
            }
            for(int m=0;m<2;m++){Arrays.sort(times[m]);Arrays.sort(bytes[m]);System.out.printf(Locale.ROOT,"lookup n=%d mode=%d median_ms=%.4f p95_ms=%.4f alloc=%d%n",n,m,times[m][150]/1e6,times[m][285]/1e6,bytes[m][150]);}
        }
        for(int n:new int[]{100,1000,1340}){
            float[][] corpus=new float[64][];for(int i=0;i<64;i++)corpus[i]=triples(n,i,false);
            long[][] times=new long[3][301],bytes=new long[3][301];int[] order={0,1,2};
            for(int i=-200;i<301;i++){
                for(int j=2;j>0;j--){int k=r.nextInt(j+1),v=order[k];order[k]=order[j];order[j]=v;}
                for(int m:order){
                    float[] fs=corpus[Math.floorMod(i,64)].clone();
                    long ab=bean.getThreadAllocatedBytes(id),st=System.nanoTime();
                    if(m==0)VoiceSortLegacy.sort(fs,n);else if(m==1)VoiceDustTripletSort.sortJava(fs,n);else if(n>=512)VoiceDustTripletSort.sort(fs,n,true);else if(!VoiceDustTripletSort.nativeSort(fs,n))throw new AssertionError();
                    long d=System.nanoTime()-st,a=bean.getThreadAllocatedBytes(id)-ab;osink=fs;
                    if(i>=0){times[m][i]=d;bytes[m][i]=a;}
                }
            }
            for(int m=0;m<3;m++){Arrays.sort(times[m]);Arrays.sort(bytes[m]);System.out.printf(Locale.ROOT,"sort n=%d mode=%d median_ms=%.4f p95_ms=%.4f alloc=%d%n",n,m,times[m][150]/1e6,times[m][285]/1e6,bytes[m][150]);}
        }
    }
    static void fallback(boolean trap){
        for(int n:new int[]{0,1,100,511,512,1340,4096,4097}){
            var input=triples(n,n,true);var old=input.clone();
            VoiceSortLegacy.sort(old,n);
            for(boolean qa:new boolean[]{false,true}){
                if(trap&&qa&&n>=512&&n<=4096)continue;
                var actual=input.clone();VoiceDustTripletSort.sort(actual,n,qa);exact(old,actual);
            }
        }
        System.out.println("PASS "+checks+" sort default/tiny/unsupported/missing capability fallback floats");
    }
    public static void main(String[]args){
        if(args.length==0){fallback(false);return;}
        System.load(args[0]);if(args.length==1)parity();else if(args[1].equals("fallback"))fallback(false);else if(args[1].equals("trap"))fallback(true);else timing();
    }
}
