#!/usr/bin/env python3
"""Qualify bounded image inversion stats over exact needInvert C++ baseline.

The C++ AndroidBitmap fixture uses a synthetic lock, not actual Android JNI.
One batched optional Rust C ABI call, no pixel copying. Native benchmark
includes bridge validation, call and owner wrapper, not Android UI timings.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE="TMessagesProj/jni/image.cpp"
SYMBOL="Java_org_telegram_messenger_Utilities_needInvert"
JNI=ROOT/"TMessagesProj/jni"
BASELINE=subprocess.check_output(["git","show",f"{BASE}:{SOURCE}"],cwd=ROOT,text=True)
BODY=BASELINE[BASELINE.index("JNIEXPORT int "+SYMBOL):BASELINE.index("JNIEXPORT void Java_org_telegram_messenger_Utilities_blurBitmap")]
COMMON=r"""
#include <algorithm>
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <random>
#include <vector>
#define JNIEXPORT
using JNIEnv=void;
using jclass=void*;
struct AndroidBitmapInfo { uint32_t width,height,stride; };
constexpr int ANDROID_BITMAP_RESULT_SUCCESS=0;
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
#include "yumi-core/include/yumi_image_invert.h"
"""
# Record the original stats independently of the native final float ratio.
ORIG_LOOP=BODY[BODY.index("    int32_t hasAlpha"):BODY.index("    AndroidBitmap_unlockPixels")]
STATS=r"""
extern "C" __attribute__((noinline))
YumiImageInvertStats old_stats(const uint8_t* pix, size_t count) {
    uint32_t width=count, height=1, stride=width*4;
"""+ORIG_LOOP+r"""
    return {static_cast<uint32_t>(hasAlpha),static_cast<uint32_t>(matching),0,static_cast<uint32_t>(total)};
}
"""
# Actual owner integration: extract the current image.cpp entry body exactly.
CURRENT=(ROOT/SOURCE).read_text()
CAND=CURRENT[CURRENT.index("JNIEXPORT int "+SYMBOL):
             CURRENT.index("JNIEXPORT void Java_org_telegram_messenger_Utilities_blurBitmap")].replace(SYMBOL,"candidate_invert")
HARNESS=r"""
#include <limits>
const char* mode;
static uint32_t version=1;
static size_t version_checks;
#if defined(TEST_LINKED) || defined(TEST_FAULT)
extern "C" uint32_t yumi_core_abi_version() {version_checks++;return version;}
#endif
#ifdef TEST_FAULT
static unsigned fault_calls;
extern "C" int32_t yumi_core_image_invert_stats_v1(const uint8_t*,size_t,YumiImageInvertStats* out){
    fault_calls++;
    if(strcmp(mode,"reject")==0)return -1;
    *out={1,UINT32_MAX,UINT32_MAX,UINT32_MAX};
    return 0;
}
#endif
extern "C" int baseline_invert(JNIEnv*,jclass,jobject);
extern "C" int candidate_invert(JNIEnv*,jclass,jobject);
extern "C" YumiImageInvertStats old_stats(const uint8_t*,size_t);
static bool equal(YumiImageInvertStats a,YumiImageInvertStats b){
    return a.has_alpha==b.has_alpha&&a.matching==b.matching&&a.ambiguous==b.ambiguous&&a.total==b.total;
}
static uint64_t assertions=0;
static void same_stats(const uint8_t* px,size_t n){
#ifdef TEST_LINKED
    YumiImageInvertStats actual{};
    auto expected=old_stats(px,n);
    assert(yumi_core_image_invert_stats_v1(px,n,&actual)==0);
    if(expected.has_alpha!=actual.has_alpha || expected.total!=actual.total || expected.matching<actual.matching || expected.matching>actual.matching+actual.ambiguous){
        fprintf(stderr,"stats bound mismatch size=%zu old=%u/%u/%u new=%u/%u+%u/%u\n",n,expected.has_alpha,expected.matching,expected.total,actual.has_alpha,actual.matching,actual.ambiguous,actual.total);
        abort();
    }
    assertions++;
#endif
}
static void compare(std::vector<uint8_t>& bytes,uint32_t w,uint32_t h,uint32_t stride=0){
    Bitmap a{{w,h,stride?stride:w*4},bytes.data()},b=a;
    auto old=baseline_invert(nullptr,nullptr,&a),now=candidate_invert(nullptr,nullptr,&b);
    assert(old==now);
    assert(a.locks==b.locks&&a.unlocks==b.unlocks);
    if(a.locks&&a.info.stride==w*4) same_stats(bytes.data(),w*h);
    assertions++;
}
static void exhaustive(){
#ifdef TEST_LINKED
    uint8_t pixel[4*16];
    // Monotonic scaling: min and max suffice. Exhaust every alpha, raw
    // min and max, including equal extrema and all-byte boundaries.
    for(unsigned a=0;a<=255;a++)for(unsigned max=0;max<=255;max++)for(unsigned min=0;min<=max;min++){
        for(unsigned q=0;q<16;q++){
            pixel[4*q+q%3]=min;pixel[4*q+(q+1)%3]=(min+max)/2;pixel[4*q+(q+2)%3]=max;pixel[4*q+3]=a;
        }
        same_stats(pixel,1);
        same_stats(pixel,16);
    }
    // Channel-order permutations and near-threshold products randomized
    // separately below; min/max proof guarantees interior channel irrelevance.
#endif
}
static void fixtures(){
    std::mt19937 rng(0x83c07136);
    for(int rep=0;rep<400;rep++){
        uint32_t w=1+rng()%150,h=1+rng()%150;
        std::vector<uint8_t> bytes(w*h*4);
        for(size_t i=0;i<bytes.size()/4;i++){
            for(unsigned j=0;j<4;j++)bytes[4*i+j]=rng();
            switch(rep%8){
            case 0: bytes[4*i+3]=0;break;
            case 1: bytes[4*i+3]=255;break;
            case 2: bytes[4*i+2]=bytes[4*i+1]=bytes[4*i];break;
            case 3: for(unsigned j=0;j<3;j++)bytes[4*i+j]=rng()%65;break;
            case 4: bytes[4*i+3]=i%37==0?0:255;break;
            }
        }
        compare(bytes,w,h);
    }
    // Final threshold is owned by C++; compare all possible total counts
    // and the nearest integral matching counts. Compact fixture sizes
    // avoid quadratic work without losing edge coverage: total from 1..128,
    // plus realistically-sized 150x150 max sample boundaries.
    for(unsigned n=1;n<=128;n++){
        for(int m=std::max(0,int(n*85/100)-1);m<=std::min(int(n),int(n*85/100)+2);m++){
            std::vector<uint8_t> bytes(n*4,255);
            for(int i=0;i<m;i++)for(unsigned j=0;j<3;j++)bytes[4*i+j]=0;
            bytes[3]=254;compare(bytes,n,1);
        }
    }
    for(int m=19123;m<=19127;m++){
        std::vector<uint8_t> bytes(22500*4,255);
        for(int i=0;i<m;i++)for(unsigned j=0;j<3;j++)bytes[4*i+j]=0;
        bytes[3]=254;compare(bytes,150,150);
    }
    // Exact saturation-equality uncertainty straddles 85%; width and rows
    // alter scalar/vector lane ownership, requiring the C++ fallback.
    for(unsigned side: {64u,100u,150u}){
        const unsigned n=side*side;
        std::vector<uint8_t> bytes(n*4,255);
        for(unsigned i=0;i<n;i++){
            if(i<n*80/100){for(unsigned j=0;j<3;j++)bytes[4*i+j]=0;}
            else if(i<n*90/100){
                unsigned max=10*(1+i%6);
                bytes[4*i]=max; bytes[4*i+1]=max-max/10; bytes[4*i+2]=max;
            }
        }
        bytes[3]=254;
        compare(bytes,side,side);
    }
    size_t tinyProbes=version_checks;
    std::vector<uint8_t> tiny(4,12);compare(tiny,1,1);
    assert(version_checks==tinyProbes);
    // Null, empty, oversize, incorrect stride, failed metadata and lock.
    assert(!baseline_invert(nullptr,nullptr,nullptr)&&!candidate_invert(nullptr,nullptr,nullptr));
    std::vector<uint8_t> bytes(22501*4,0);
    compare(bytes,0,1);compare(bytes,1,0);compare(bytes,151,150);compare(bytes,100,50,401);
    for(auto dims: {AndroidBitmapInfo{65536,65536,262144},
                     AndroidBitmapInfo{0x40000001u,1,4}}){
        Bitmap b{dims,bytes.data()};
        assert(!candidate_invert(nullptr,nullptr,&b)&&!b.locks&&!b.unlocks);
        assertions++;
    }
    Bitmap nullPixels{{100,100,400},nullptr};
    assert(!candidate_invert(nullptr,nullptr,&nullPixels)&&nullPixels.locks==1&&nullPixels.unlocks==1);
    assertions++;
    for(unsigned f=0;f<2;f++){
        Bitmap a{{100,100,400},bytes.data()},b=a;
        if(!f)a.info_error=b.info_error=-1;else a.lock_error=b.lock_error=-1;
        assert(!baseline_invert(nullptr,nullptr,&a)&&!candidate_invert(nullptr,nullptr,&b));
        assert(!a.locks&&!a.unlocks&&!b.locks&&!b.unlocks);assertions++;
    }
#ifdef TEST_LINKED
    YumiImageInvertStats stats{91,92,94,93},saved=stats;
    assert(yumi_core_image_invert_stats_v1(nullptr,1,&stats)==-1&&equal(stats,saved));
    assert(yumi_core_image_invert_stats_v1(bytes.data(),0,&stats)==-1&&equal(stats,saved));
    assert(yumi_core_image_invert_stats_v1(bytes.data(),22501,&stats)==-1&&equal(stats,saved));
    assert(yumi_core_image_invert_stats_v1(bytes.data(),1,nullptr)==-1);
    alignas(4) uint8_t raw[16]={0};
    assert(yumi_core_image_invert_stats_v1(raw,4,reinterpret_cast<YumiImageInvertStats*>(raw))==-1);
    assert(yumi_core_image_invert_stats_v1(bytes.data(),1,reinterpret_cast<YumiImageInvertStats*>(raw+1))==-1);
#endif
}
static volatile uint32_t sink;
static double timing(int(*fn)(JNIEnv*,jclass,jobject),Bitmap& b,unsigned n){
    auto begin=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++){sink=sink+(uint32_t)fn(nullptr,nullptr,&b);}
    auto end=std::chrono::steady_clock::now();
    return std::chrono::duration<double,std::micro>(end-begin).count()/n;
}
static void benchmark(){
    std::mt19937 rng(0x31337);
    for(unsigned side: {1u,16u,100u,150u})for(unsigned pattern=0;pattern<5;pattern++){
        std::vector<uint8_t> bytes(side*side*4);
        for(unsigned i=0;i<side*side;i++){
            for(unsigned j=0;j<4;j++)bytes[4*i+j]=rng();
            if(pattern==0)bytes[4*i+3]=255;
            if(pattern==1)bytes[4*i+3]=0;
            if(pattern==2)bytes[4*i+3]=i%17?255:0;
            if(pattern==3)for(unsigned j=0;j<3;j++)bytes[4*i+j]=rng()%64;
        }
        Bitmap a{{side,side,side*4},bytes.data()},b=a;
        unsigned n=side<20?100000:1000;
        timing(baseline_invert,a,1);timing(candidate_invert,b,1);
        double l[7],r[7];
        for(int k=0;k<7;k++){
            if(k%2==0){l[k]=timing(baseline_invert,a,n);r[k]=timing(candidate_invert,b,n);}
            else{r[k]=timing(candidate_invert,b,n);l[k]=timing(baseline_invert,a,n);}
        }
        std::sort(l,l+7);std::sort(r,r+7);
        printf("%u px pattern %u: C++ %.3f us; Rust %.3f us; %.2fx\n",side*side,pattern,l[3],r[3],l[3]/r[3]);
    }
}
int main(int argc,char** argv){
    mode=argc>1?argv[1]:"legacy";
#ifdef TEST_LINKED
    version=strcmp(mode,"mismatch")==0?2:1;
#endif
    if(strcmp(mode,"native")==0)exhaustive();
    fixtures();
#ifdef TEST_FAULT
    assert(fault_calls>0);
#endif
    if(strcmp(mode,"native")==0||strcmp(mode,"mismatch")==0||strcmp(mode,"reject")==0||strcmp(mode,"invalid")==0) assert(version_checks>0);
    else assert(version_checks==0);
    printf("PASS %s: %llu exact baseline stats/final decisions and owner comparisons\n",mode,
           (unsigned long long)assertions);
    if(argc>2&&strcmp(mode,"native")==0)benchmark();
}
"""

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cc=os.environ.get("CXX","c++")
    rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="image-invert-r3-") as d:
        tmp=Path(d)
        (tmp/"baseline.cpp").write_text(COMMON+'extern "C" {\n'+BODY.replace(SYMBOL,"baseline_invert")+"}\n"+STATS)
        (tmp/"candidate.cpp").write_text(COMMON+'extern "C" {\n'+CAND+"}\n")
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",str(JNI)]
        subprocess.run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
                        "--crate-name","invert_r3",str(JNI/"yumi-core/src/image_invert.rs"),
                        "-o",str(tmp/"image.a")],check=True)
        subprocess.run([cc,*flags,"-c",str(tmp/"baseline.cpp"),"-o",str(tmp/"base.o")],check=True)
        for mode in ("legacy","missing","mismatch","reject","invalid","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_INVERT_EXPERIMENT=1"]
            linked=mode in ("mismatch","native")
            libs=["-Wl,--whole-archive",str(tmp/"image.a"),"-Wl,--no-whole-archive","-ldl","-lpthread","-lm"] if linked else []
            harness_defs=["-DTEST_LINKED"] if linked else ["-DTEST_FAULT"] if mode in ("reject","invalid") else []
            subprocess.run([cc,*flags,*defs,*harness_defs,str(tmp/"candidate.cpp"),
                            str(tmp/"main.cpp"),str(tmp/"base.o"),*libs,"-o",str(tmp/"test")],check=True)
            subprocess.run([str(tmp/"test"),mode]+(["bench"] if args.bench else []),check=True)

if __name__=="__main__":
    main()
