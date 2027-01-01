#!/usr/bin/env python3
"""Verify exact R1 averageBitmapColor against a bounded Rust SIMD-friendly ROI.

Exact production owner extraction. Synthetic bitmap locking only.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE="TMessagesProj/jni/image.cpp"
SYMBOL="Java_org_telegram_messenger_Utilities_averageBitmapColor"
BASELINE=subprocess.check_output(["git","show",f"{BASE}:{SOURCE}"],cwd=ROOT,text=True)
def extract(text):
    point=text.index(SYMBOL)
    start=text.rfind('extern "C"',0,point)
    end=text.index("// ALPHA_8 -> RGBA_8888 expansion.",point)
    return text[start:text.rfind("// --------",start,end)]
BODY=extract(BASELINE)
COMMON=r"""
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <algorithm>
#include <random>
#include <vector>
#include <climits>
#define JNIEXPORT
#define JNICALL
using JNIEnv=void;
using jclass=void*;
using jint=int32_t;
struct AndroidBitmapInfo { uint32_t width,height,stride,format=1; };
constexpr int ANDROID_BITMAP_RESULT_SUCCESS=0, ANDROID_BITMAP_FORMAT_RGBA_8888=1;
struct Bitmap {
    AndroidBitmapInfo info;
    uint8_t *pixels;
    int info_error=0, lock_error=0;
    unsigned locks=0, unlocks=0;
};
using jobject=Bitmap*;
static int AndroidBitmap_getInfo(JNIEnv*,jobject b,AndroidBitmapInfo* out) {
    if(b->info_error)return b->info_error;
    *out=b->info; return 0;
}
static int AndroidBitmap_lockPixels(JNIEnv*,jobject b,void** out) {
    if(b->lock_error)return b->lock_error;
    *out=b->pixels; b->locks++;return 0;
}
static int AndroidBitmap_unlockPixels(JNIEnv*,jobject b){b->unlocks++;return 0;}
#include "yumi-core/include/yumi_image_average.h"
"""
HARNESS=r"""
static const char* mode;
static uint32_t version=1;
static size_t probes;
#if defined(TEST_LINKED) || defined(TEST_FAULT)
extern "C" uint32_t yumi_core_abi_version(){probes++;return version;}
#endif
#ifdef TEST_FAULT
static size_t fault_calls;
extern "C" int32_t yumi_core_rgba_region_sums_v1(const uint8_t*,size_t,uint32_t,uint32_t,size_t,YumiRgbaSums* out){
    fault_calls++;
    if(strcmp(mode,"reject")==0)return -1;
    *out={UINT32_MAX,UINT32_MAX,UINT32_MAX,UINT32_MAX};return 0;
}
#endif
extern "C" jint baseline_average(JNIEnv*,jclass,jobject,jint,jint,jint,jint);
extern "C" jint candidate_average(JNIEnv*,jclass,jobject,jint,jint,jint,jint);
static uint64_t checks=0;
static void same(Bitmap b,int l,int t,int r,int d){
    auto a=b;
    auto old=baseline_average(nullptr,nullptr,&a,l,t,r,d);
    auto now=candidate_average(nullptr,nullptr,&b,l,t,r,d);
    assert(old==now&&a.locks==b.locks&&a.unlocks==b.unlocks);
    checks++;
#ifdef TEST_LINKED
    if(a.locks && (uint64_t)(r-l)*(d-t)<=(1u<<24)){
        const uint8_t *base = a.pixels+(size_t)t*a.info.stride+(size_t)l*4;
        YumiRgbaSums got{},expected{};
        for(int y=t;y<d;y++)for(int x=l;x<r;x++){
            const auto *p=a.pixels+(size_t)y*a.info.stride+(size_t)x*4;
            expected.red+=p[0];expected.green+=p[1];expected.blue+=p[2];expected.alpha+=p[3];
        }
        assert(yumi_core_rgba_region_sums_v1(base,(size_t)(d-t-1)*a.info.stride+(size_t)(r-l)*4,r-l,d-t,a.info.stride,&got)==0);
        assert(got.red==expected.red&&got.green==expected.green&&got.blue==expected.blue&&got.alpha==expected.alpha);
        checks++;
    }
#endif
}
static void fixtures(){
    std::mt19937 rng(0x821210);
    for(unsigned i=0;i<700;i++){
        unsigned w=1+rng()%600,h=1+rng()%250,stride=w*4+(i%4)*4;
        std::vector<uint8_t> pixels((size_t)stride*h);
        for(auto& b:pixels)b=i%5==0?255:i%5==1?0:(uint8_t)rng();
        Bitmap b{{w,h,stride,1},pixels.data()};
        int l=rng()%w,t=rng()%h,r=l+1+rng()%(w-l),d=t+1+rng()%(h-t);
        same(b,l,t,r,d);
        same(b,0,0,w,h);
    }
    for(auto size:{std::pair<int,int>{1080,240}, {1080,2400}, {3840,216}, {4096,4096}, {4097,4096}}){
        int w=size.first,h=size.second;
        std::vector<uint8_t> px((size_t)w*h*4,255);
        Bitmap b{{(uint32_t)w,(uint32_t)h,(uint32_t)w*4,1},px.data()};
        size_t before=probes;
        same(b,0,0,w,h);
        if((uint64_t)w*h>(1u<<24))assert(probes==before);
        if(h>2&&w>2)same(b,1,1,w-1,h-1);
    }
    uint8_t bytes[64]={0};
    Bitmap tiny{{2,2,8,1},bytes};
    auto before=probes;same(tiny,0,0,1,1);assert(probes==before);
    assert(!candidate_average(nullptr,nullptr,nullptr,0,0,1,1));
    for(auto coords:{std::array<int,4>{-1,0,1,1},{0,-1,1,1},{0,0,0,1},{0,0,1,0},{0,0,3,2}}){
        same(tiny,coords[0],coords[1],coords[2],coords[3]);
    }
    for(unsigned k=0;k<4;k++){
        Bitmap invalid=tiny;
        if(k==0)invalid.info_error=-1;
        if(k==1)invalid.lock_error=-1;
        if(k==2)invalid.info.format=2;
        if(k==3)invalid.info.stride=7;
        same(invalid,0,0,2,2);
    }
#ifdef TEST_LINKED
    YumiRgbaSums out{5,6,7,8}, saved=out;
    assert(yumi_core_rgba_region_sums_v1(nullptr,8,2,1,8,&out)==-1);
    assert(yumi_core_rgba_region_sums_v1(bytes,8,2,1,8,nullptr)==-1);
    assert(yumi_core_rgba_region_sums_v1(bytes,7,2,1,8,&out)==-1);
    assert(yumi_core_rgba_region_sums_v1(bytes,8,2,1,7,&out)==-1);
    assert(yumi_core_rgba_region_sums_v1(bytes,8,2,0,8,&out)==-1);
    assert(yumi_core_rgba_region_sums_v1(bytes,8,2,1,8,reinterpret_cast<YumiRgbaSums*>(bytes+1))==-1);
    alignas(4) uint8_t overlap[32]={0};
    assert(yumi_core_rgba_region_sums_v1(overlap,16,2,2,8,reinterpret_cast<YumiRgbaSums*>(overlap))==-1);
    assert(out.red==saved.red&&out.green==saved.green&&out.blue==saved.blue&&out.alpha==saved.alpha);
#endif
    Bitmap nullPixels{{2,2,8,1},nullptr};
    assert(!candidate_average(nullptr,nullptr,&nullPixels,0,0,2,2)&&nullPixels.locks==1&&nullPixels.unlocks==1);
    checks++;
}
static volatile uint32_t sink;
using Fn=jint(*)(JNIEnv*,jclass,jobject,jint,jint,jint,jint);
static double timing(Fn fn,Bitmap& b,int l,int t,int r,int d,unsigned n){
    auto start=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)sink=sink+fn(nullptr,nullptr,&b,l,t,r,d);
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-start).count()/n;
}
static void bench(){
    std::mt19937 rng(0x12345);
    for(auto dims:{std::pair<unsigned,unsigned>{16,16},{100,100},{1080,240},{1080,2400},{3840,216},{4096,4096}}){
        unsigned w=dims.first,h=dims.second;
        for(unsigned kind=0;kind<2;kind++){
            unsigned stride=w*4+kind*16;
            std::vector<uint8_t> pixels((size_t)stride*h);
            for(auto &v:pixels)v=(uint8_t)rng();
            Bitmap a{{w,h,stride,1},pixels.data()},b=a;
            unsigned n=std::max(3u,std::min(10000u,5000000u/(w*h)));
            int left=kind?1:0,right=kind?w-1:w;
            timing(baseline_average,a,left,0,right,h,1);timing(candidate_average,b,left,0,right,h,1);
            double l[7],r[7];
            for(unsigned i=0;i<7;i++){
                if(i%2==0){l[i]=timing(baseline_average,a,left,0,right,h,n);r[i]=timing(candidate_average,b,left,0,right,h,n);}
                else{r[i]=timing(candidate_average,b,left,0,right,h,n);l[i]=timing(baseline_average,a,left,0,right,h,n);}
            }
            std::sort(l,l+7);std::sort(r,r+7);
            printf("%ux%u stride-kind %u: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,kind,l[3],r[3],l[3]/r[3]);
        }
    }
}
int main(int argc,char** argv){
    mode=argv[1];
    version=strcmp(mode,"mismatch")==0?2:1;
    fixtures();
    bool expected=strcmp(mode,"native")==0||strcmp(mode,"mismatch")==0||strcmp(mode,"reject")==0||strcmp(mode,"invalid")==0;
    assert(expected?probes>0:probes==0);
#ifdef TEST_FAULT
    assert(fault_calls>0);
#endif
    printf("PASS %s: %llu decisions/raw sums/owner checks\n",mode,(unsigned long long)checks);
    if(argc>2&&strcmp(mode,"native")==0)bench();
}
"""
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--bench",action="store_true")
    args=p.parse_args()
    cc=os.environ.get("CXX","c++")
    rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="avg-r5-") as d:
        tmp=Path(d)
        current=extract((ROOT/SOURCE).read_text())
        assert 'yumi_core_rgba_region_sums_v1' in current
        (tmp/"base.cpp").write_text(COMMON+BODY.replace(SYMBOL,"baseline_average"))
        (tmp/"candidate.cpp").write_text(COMMON+current.replace(SYMBOL,"candidate_average"))
        (tmp/"main.cpp").write_text(COMMON+'#include <array>\n'+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","avg_r5",JNI/"yumi-core/src/image_average.rs","-o",tmp/"avg.a"])
        run([cc,*flags,"-c",tmp/"base.cpp","-o",tmp/"base.o"])
        for mode in ("legacy","missing","mismatch","reject","invalid","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_AVERAGE_EXPERIMENT=1"]
            linked=mode in ("mismatch","native")
            testdefs=["-DTEST_LINKED"] if linked else ["-DTEST_FAULT"] if mode in ("reject","invalid") else []
            libs=["-Wl,--whole-archive",tmp/"avg.a","-Wl,--no-whole-archive","-ldl","-lpthread","-lm"] if linked else []
            run([cc,*flags,*defs,*testdefs,tmp/"candidate.cpp",tmp/"main.cpp",tmp/"base.o",*libs,"-o",tmp/"test"])
            run([tmp/"test",mode]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
