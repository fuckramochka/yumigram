#!/usr/bin/env python3
"""Qualification of photo enhancement CDT: exact baseline/current real host JNI.

The legacy C++ owner retains tile coordinate rounding, clipping/CDF and
texture bytes, candidate Rust handles only the bounded histogram.
Actual host JVM/direct ByteBuffers, no Android GL/device timing claim.
"""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SYMBOL="Java_org_telegram_messenger_Utilities_calcCDT"
SOURCE="TMessagesProj/jni/image.cpp"
BASELINE=subprocess.check_output(["git","show",f"{BASE}:{SOURCE}"],cwd=ROOT,text=True)
def extract(text):
    start=text.index("const uint32_t PGPhotoEnhanceHistogramBins =")
    end=text.index("#define SQUARE",start)
    return text[start:end]
BODY=extract(BASELINE)
COMMON=r"""
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <cstring>
#include <cmath>
#include <atomic>
#include <limits.h>
#define MAX(x,y) ((x)>(y)) ? (x) : (y)
#define MIN(x,y) ((x)<(y)) ? (x) : (y)
#include "yumi-core/include/yumi_image_cdt.h"
"""
ORIG_HIST=BODY[BODY.index("    memset(hist,"):BODY.index("    for (i = 0; i < totalSegments; i++)")]
RAW_OLD=r"""
JNIEXPORT void Java_org_telegram_messenger_Utilities_oldHistogram(JNIEnv *env, jclass, jobject data, jint width, jint height, jobject out) {
    float imageWidth = width, imageHeight = height;
    uint32_t totalSegments = PGPhotoEnhanceSegments * PGPhotoEnhanceSegments;
    const auto *bytes = static_cast<const uint8_t*>(env->GetDirectBufferAddress(data));
    auto *hist = static_cast<uint32_t*>(env->GetDirectBufferAddress(out));
"""+ORIG_HIST+r"""
}
"""
RAW_NEW=r"""
JNIEXPORT jint Java_org_telegram_messenger_Utilities_rustHistogram(JNIEnv *env, jclass,jobject data,jint width,jint height,jobject out) {
    if (!yumi_core_cdt_histogram_v1) return -99;
    float imageWidth=width,imageHeight=height;
    const auto cuts=cdtTileCuts(width,height,PGPhotoEnhanceSegments/imageWidth,PGPhotoEnhanceSegments/imageHeight);
    return yumi_core_cdt_histogram_v1(static_cast<const uint8_t*>(env->GetDirectBufferAddress(data)),
        static_cast<size_t>(width)*height*4,width,height,&cuts,
        static_cast<uint32_t*>(env->GetDirectBufferAddress(out)),4096);
}
JNIEXPORT jint Java_org_telegram_messenger_Utilities_checkCuts(JNIEnv*,jclass) {
    uint64_t cases=0;
    // Every possible axis coordinate across 4..8192, including odd sizes.
    // Wide dimensions: check neighbors at each quarter and final coordinate.
    for(uint32_t extent=4;extent<=8192;extent++){
        float mul=4.0f/static_cast<float>(extent);
        auto cuts=cdtTileCuts(extent,extent,mul,mul);
        for(uint32_t j=0;j<extent;j++){
            unsigned tile=(j>=cuts.x[1])+(j>=cuts.x[2])+(j>=cuts.x[3]);
            if(tile!=static_cast<uint32_t>(j*mul))return -1;
            cases++;
        }
    }
    return static_cast<jint>(cases);
}
"""
VERSION=r"""
#include <jni.h>
#include <stdint.h>
#include <atomic>
#include "yumi-core/include/yumi_image_cdt.h"
static std::atomic<int> probes{0};
#ifdef TEST_VERSION
extern "C" uint32_t yumi_core_abi_version(){probes++;return TEST_VERSION;}
#endif
#ifdef TEST_REJECT
extern "C" int32_t yumi_core_cdt_histogram_v1(const uint8_t*, size_t, uint32_t, uint32_t,
      const YumiCdtTileCuts*, uint32_t*, size_t){return -1;}
#endif
extern "C" JNIEXPORT jint Java_org_telegram_messenger_Utilities_probes(JNIEnv*,jclass){return probes.load();}
"""
JAVA=r"""
package org.telegram.messenger;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class Utilities {
    static native void baselineCDT(ByteBuffer input,int w,int h,ByteBuffer out,ByteBuffer scratch);
    static native void calcCDT(ByteBuffer input,int w,int h,ByteBuffer out,ByteBuffer scratch);
    static native void oldHistogram(ByteBuffer input,int w,int h,ByteBuffer out);
    static native int rustHistogram(ByteBuffer input,int w,int h,ByteBuffer out);
    static native int checkCuts();
    static native int probes();
    static final int OUT=4*16*256,SCRATCH=4*16*2*(256+1);
    static final int PAD=16;
    static String MODE;
    static final AtomicInteger checks=new AtomicInteger();
    static ByteBuffer buffer(int n,byte v) {
        var b=ByteBuffer.allocateDirect(n);
        for(int i=0;i<n;i++)b.put(i,v);
        return b;
    }
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    static boolean eq(ByteBuffer a,ByteBuffer b){return a.equals(b);}
    static ByteBuffer input(int w,int h,int pattern,int seed){
        var r=new Random(seed);
        var in=ByteBuffer.allocateDirect(w*h*4);
        for(int i=0;i<w*h;i++){
            in.putInt(i*4,r.nextInt());
            if(pattern==1)in.put(i*4+2,(byte)0);
            else if(pattern==2)in.put(i*4+2,(byte)255);
            else if(pattern==3)in.put(i*4+2,(byte)(i%17));
            else if(pattern==4)in.put(i*4+2,(byte)((i/w+i%w)%256));
        }
        return in;
    }
    static void verify(int w,int h,int p,int seed){
        var in=input(w,h,p,seed);
        int inputHash=in.hashCode();
        var a=buffer(OUT+PAD,(byte)0x5d);var b=buffer(OUT+PAD,(byte)0x5d);
        var sa=buffer(SCRATCH+PAD,(byte)0x63);var sb=buffer(SCRATCH+PAD,(byte)0x63);
        baselineCDT(in,w,h,a,sa);calcCDT(in,w,h,b,sb);
        check(eq(a,b),"CDT output "+w+"x"+h+" p="+p);
        check(eq(sa,sb),"CDT scratch "+w+"x"+h+" p="+p);
        checks.incrementAndGet();
        if(MODE.equals("native") && (long)w*h<=4096L*4096){
            var ha=buffer(OUT+PAD,(byte)0x67);var hb=buffer(OUT+PAD,(byte)0x67);
            oldHistogram(in,w,h,ha);
            check(rustHistogram(in,w,h,hb)==0&&eq(ha,hb),"raw histogram "+w+"x"+h+" p="+p);
            checks.incrementAndGet();
        }
        check(inputHash==in.hashCode(),"input buffer changed "+w+"x"+h);
    }
    static void invalid(){
        var in=buffer(4096,(byte)53); var out=buffer(OUT,(byte)81);var scratch=buffer(SCRATCH,(byte)97);
        var ine=buffer(4096,(byte)53);var oute=buffer(OUT,(byte)81);var scratche=buffer(SCRATCH,(byte)97);
        calcCDT(in,3,100,out,scratch);
        calcCDT(in,100,100,out,scratch);
        calcCDT(null,16,16,out,scratch);
        calcCDT(in,16,16,null,scratch);
        calcCDT(in,16,16,out,null);
        calcCDT(ByteBuffer.allocate(4096),16,16,out,scratch);
        calcCDT(in,Integer.MAX_VALUE,Integer.MAX_VALUE,out,scratch);
        calcCDT(in,16,16,out,ByteBuffer.allocateDirect(SCRATCH-1));
        calcCDT(in,16,16,ByteBuffer.allocateDirect(OUT-1),scratch);
        var misaligned=buffer(SCRATCH+1,(byte)97);misaligned.position(1);
        calcCDT(in,16,16,out,misaligned.slice());
        calcCDT(in,16,16,out,out);
        calcCDT(out,16,16,out,scratch);
        calcCDT(in,16,16,scratch,scratch);
        calcCDT(scratch,16,16,out,scratch);
        check(eq(in,ine)&&eq(out,oute)&&eq(scratch,scratche),"invalid input altered owner buffers");
        checks.addAndGet(14);
    }
    static double time(ByteBuffer in,int w,int h,ByteBuffer out,ByteBuffer sc,boolean rust,int n) {
        long t=System.nanoTime();
        for(int j=0;j<n;j++)if(rust)calcCDT(in,w,h,out,sc);else baselineCDT(in,w,h,out,sc);
        return (System.nanoTime()-t)*1e-6/n;
    }
    static void benchmark(){
        int[][] sizes={{16,16},{100,100},{256,256},{640,480},{1080,1920},{1920,1080},{3840,2160}};
        for(int[] s:sizes)for(int p:new int[]{0,1,4}){
            int w=s[0],h=s[1],n=Math.max(5,Math.min(150,4000000/(w*h)));
            var in=input(w,h,p,57341);var out=buffer(OUT,(byte)0);var sc=buffer(SCRATCH,(byte)0);
            time(in,w,h,out,sc,false,3);time(in,w,h,out,sc,true,3);
            double[] a=new double[7],b=new double[7];
            for(int k=0;k<7;k++){
                if(k%2==0){a[k]=time(in,w,h,out,sc,false,n);b[k]=time(in,w,h,out,sc,true,n);}
                else{b[k]=time(in,w,h,out,sc,true,n);a[k]=time(in,w,h,out,sc,false,n);}
            }
            Arrays.sort(a);Arrays.sort(b);
            System.out.printf("%dx%d p%d: C++ %.4f ms; Rust %.4f ms; %.2fx (%d repeats)%n",
                              w,h,p,a[3],b[3],a[3]/b[3],n);
        }
    }
    public static void main(String[] args)throws Exception{
        System.load(args[0]);MODE=args[1];
        int cuts=checkCuts();
        check(cuts>33000000,"tile boundary coverage "+cuts);
        int before=probes();
        var r=new Random(92341);
        for(int k=0;k<420;k++)verify(4+r.nextInt(400),4+r.nextInt(400),k%5,k);
        for(int[] size:new int[][]{{4,4},{5,17},{8,128},{127,128},{128,127},{100,100},
                {640,480},{1920,1080},{1080,1920},{3840,2160},{2160,3840},{4096,4096}}){
            for(int p=0;p<5;p++)verify(size[0],size[1],p,3715+p);
        }
        // One valid larger-than-Rust-bound image must take C++ rather than
        // being rejected or truncated. No version probe on this call.
        int over=probes();verify(4097,4096,3,123);check(probes()==over,"oversize Rust FFI probe");
        invalid();
        // Each thread owns disjoint direct buffers, exercising actual JNI
        // calls and both independent histogram scans concurrently.
        ExecutorService pool=Executors.newFixedThreadPool(4);
        CountDownLatch ready=new CountDownLatch(4),start=new CountDownLatch(1);
        List<Future<?>> tasks=new ArrayList<>();
        try{
            for(int thread=0;thread<4;thread++){
                final int tid=thread;
                tasks.add(pool.submit(()->{
                    ready.countDown();start.await();
                    for(int j=0;j<15;j++)verify(320+tid*7,240+j, (j+tid)%5,tid*100+j);
                    return null;
                }));
            }
            check(ready.await(30,TimeUnit.SECONDS),"parallel start");
            start.countDown();
            for(var t:tasks)t.get(120,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        boolean probed=MODE.equals("native")||MODE.equals("mismatch")||MODE.equals("reject");
        check(probed?probes()>before:probes()==before,"unexpected probe count");
        int first=probes();verify(4,4,0,22);check(probes()==first,"tiny FFI probe");
        System.out.printf("PASS %s: %d complete output/scratch or raw histogram checks, %d axis-coordinate checks%n",
                           MODE,checks.get(),cuts);
        if(args.length>2&&MODE.equals("native"))benchmark();
    }
}
"""
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jni-headers",type=Path)
    parser.add_argument("--bench",action="store_true")
    args=parser.parse_args()
    java_home=Path(os.environ["JAVA_HOME"]) if "JAVA_HOME" in os.environ else Path(shutil.which("java")).resolve().parents[1]
    headers=args.jni_headers.resolve() if args.jni_headers else java_home/"include"
    java=java_home/"bin/java"
    rustc=os.environ.get("RUSTC","rustc")
    cxx=os.environ.get("CXX","c++")
    with tempfile.TemporaryDirectory(prefix="cdt-jni-r4-") as d:
        tmp=Path(d)
        curr=extract((ROOT/SOURCE).read_text())
        assert "yumi_core_cdt_histogram_v1" in curr,"actual owner must be integrated"
        (tmp/"baseline.cpp").write_text(COMMON+'extern "C" {\n'+BODY.replace(SYMBOL,"Java_org_telegram_messenger_Utilities_baselineCDT")+RAW_OLD+"}\n")
        (tmp/"candidate.cpp").write_text(COMMON+'extern "C" {\n'+curr+RAW_NEW+"}\n")
        (tmp/"version.cpp").write_text(VERSION)
        (tmp/"Utilities.java").write_text(JAVA)
        flags=["-std=c++17","-O2","-fPIC","-ffast-math","-funroll-loops",
               "-fno-strict-aliasing","-fno-math-errno","-I",headers,"-I",headers/"linux","-I",JNI]
        def run(argv):subprocess.run([str(x) for x in argv],check=True)
        run([cxx,*flags,"-c",tmp/"baseline.cpp","-o",tmp/"base.o"])
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","cdt_r4",JNI/"yumi-core/src/image_cdt.rs","-o",tmp/"hist.a"])
        run([java,"-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,tmp/"Utilities.java"])
        for mode in ("legacy","missing","mismatch","reject","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_CDT_EXPERIMENT=1"]
            ver=[] if mode in ("legacy","missing") else ["-DTEST_VERSION="+("2" if mode=="mismatch" else "1")]
            if mode=="reject":ver+=["-DTEST_REJECT"]
            lib=tmp/("lib"+mode+".so")
            rs=["-Wl,--whole-archive",tmp/"hist.a","-Wl,--no-whole-archive"] if mode in ("native","mismatch") else []
            run([cxx,*flags,*defs,"-c",tmp/"candidate.cpp","-o",tmp/"cand.o"])
            run([cxx,*flags,*ver,"-c",tmp/"version.cpp","-o",tmp/"version.o"])
            run([cxx,"-shared","-Wl,--no-undefined",tmp/"base.o",tmp/"cand.o",
                 tmp/"version.o",*rs,"-ldl","-lpthread","-lm","-o",lib])
            run([java,"-Xcheck:jni","-Xmx512m","-cp",tmp,"org.telegram.messenger.Utilities",
                 lib,mode]+(["bench"] if args.bench else []))

if __name__=="__main__":
    main()
