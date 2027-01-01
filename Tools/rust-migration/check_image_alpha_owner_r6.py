#!/usr/bin/env python3
"""Exact local animation alpha-conversion C++ JNI owner parity and cost.

Synthetic AndroidBitmap lock boundary, real original/current owner body.
No Android codec or physical-device timing claim.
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
BASELINE=subprocess.check_output(["git","show",f"{BASE}:{SOURCE}"],cwd=ROOT,text=True)
SYMBOL="Java_org_telegram_messenger_Utilities_extractAlpha"
def extract(text):
    start=text.index("static void extract_alpha_contiguous")
    end=text.index("\n}\n\n}",text.index(SYMBOL,start))+3
    return text[start:end]
BODY=extract(BASELINE)
CURRENT=extract((ROOT/SOURCE).read_text())
COMMON=r"""
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <random>
#include <vector>
#include <algorithm>
#define JNIEXPORT
#define JNICALL
using jclass=void*; using jboolean=bool;
constexpr bool JNI_TRUE=true,JNI_FALSE=false;
struct AndroidBitmapInfo{uint32_t width,height,stride,format;};
constexpr int ANDROID_BITMAP_RESULT_SUCCESS=0,ANDROID_BITMAP_FORMAT_RGBA_8888=1,ANDROID_BITMAP_FORMAT_A_8=8;
struct Bitmap{AndroidBitmapInfo info;uint8_t* pixels;int info_err=0,lock_err=0;unsigned locks=0,unlocks=0;};
using jobject=Bitmap*;
struct JNIEnv{bool IsSameObject(jobject a,jobject b){return a==b;}};
static int AndroidBitmap_getInfo(JNIEnv*,jobject b,AndroidBitmapInfo*out){
    if(!b||b->info_err)return -1;*out=b->info;return 0;
}
static int AndroidBitmap_lockPixels(JNIEnv*,jobject b,void**out){
    if(!b||b->lock_err)return -1;*out=b->pixels;b->locks++;return 0;
}
static int AndroidBitmap_unlockPixels(JNIEnv*,jobject b){b->unlocks++;return 0;}
#include "yumi-core/include/yumi_image_alpha.h"
"""
HARNESS=r"""
static const char* mode;static unsigned probes=0;
#if defined(TEST_LINKED)||defined(TEST_REJECT)
extern "C" uint32_t yumi_core_abi_version(){probes++;return strcmp(mode,"mismatch")==0?2:1;}
#endif
#ifdef TEST_REJECT
static unsigned rejects=0;
extern "C" int32_t yumi_core_extract_alpha_v1(const uint8_t*,size_t,uint8_t*,size_t,uint32_t,uint32_t,size_t,size_t){
    rejects++;return -1;
}
#endif
extern "C" jboolean baseline_alpha(JNIEnv*,jclass,jobject,jobject);
extern "C" jboolean candidate_alpha(JNIEnv*,jclass,jobject,jobject);
static uint64_t cases=0,bytes=0;
static bool balanced(Bitmap& a,Bitmap& b){return a.locks==a.unlocks&&b.locks==b.unlocks;}
static void verify(unsigned w,unsigned h,unsigned si,unsigned so,unsigned pattern){
    std::vector<uint8_t> src((size_t)si*h),a((size_t)so*h+16,0x9f),b=a;
    std::mt19937 rng(0x149b5+pattern);
    for(size_t i=0;i<src.size();i++)src[i]=pattern%3==0?(uint8_t)i:pattern%3==1?255:(uint8_t)rng();
    auto saved=src;
    Bitmap inOld{{w,h,si,1},src.data()},outOld{{w,h,so,8},a.data()};
    Bitmap inNew{{w,h,si,1},src.data()},outNew{{w,h,so,8},b.data()};JNIEnv env;
    auto old=baseline_alpha(&env,nullptr,&inOld,&outOld);
    auto now=candidate_alpha(&env,nullptr,&inNew,&outNew);
    assert(old&&now&&src==saved&&a==b&&balanced(inOld,outOld)&&balanced(inNew,outNew));
    assert(inOld.locks==inNew.locks&&outOld.locks==outNew.locks);
    bytes+=a.size();cases++;
}
static void invalid(){
    alignas(4) uint8_t src[1024]={0},dst[256];memset(dst,0x7a,256);
    Bitmap a{{16,16,64,1},src},b{{16,16,16,8},dst};JNIEnv env;
    assert(!candidate_alpha(&env,nullptr,nullptr,&b));
    assert(!candidate_alpha(&env,nullptr,&a,nullptr));
    assert(!candidate_alpha(&env,nullptr,&a,&a));
    for(unsigned k=0;k<11;k++){
        Bitmap in=a,out=b;
        switch(k){
            case 0: in.info_err=-1;break;
            case 1: out.info_err=-1;break;
            case 2: in.info.format=8;break;
            case 3: out.info.format=1;break;
            case 4: in.info.stride=63;break;
            case 5: out.info.stride=15;break;
            case 6: in.info.width=0x40000001u;out.info.width=in.info.width;break;
            case 7: in.info.width=15;break;
            case 8: in.lock_err=-1;break;
            case 9: out.lock_err=-1;break;
            case 10: in.info.stride=65;break;
        }
        assert(!candidate_alpha(&env,nullptr,&in,&out)&&balanced(in,out));cases++;
    }
    for(unsigned k=0;k<4;k++){
        Bitmap in=a,out=b;
        if(k==0)in.pixels=nullptr;
        if(k==1)out.pixels=nullptr;
        if(k==2)out.pixels=src+4;
        if(k==3)in.pixels=src+1;
        assert(!candidate_alpha(&env,nullptr,&in,&out)&&balanced(in,out));
        cases++;
    }
    for(auto c:dst)assert(c==0x7a);
    for(auto c:src)assert(c==0);
}
static void fixtures(){
    for(unsigned w=1;w<=257;w++){
        for(unsigned h:{1u,2u,9u}){
            verify(w,h,w*4,w,w+h);
            verify(w,h,w*4+16,w+7,w+h+1);
        }
    }
    std::mt19937 rng(0x171711);
    for(int i=0;i<150;i++){
        unsigned w=1+rng()%600,h=1+rng()%500;
        unsigned si=w*4+(rng()%8)*4; unsigned so=w+rng()%13;
        verify(w,h,si,so,i);
    }
    for(auto size:{std::pair<unsigned,unsigned>{128,128},{256,256},{512,512},{1024,1024},{4096,4096}}){
        verify(size.first,size.second,size.first*4,size.first,3);
        verify(size.first,size.second,size.first*4+8,size.first+7,4);
    }
    auto n=probes;
    verify(4,4,16,4,3);assert(probes==n);
    verify(4097,4096,4097*4,4097,4);assert(probes==n);
    invalid();
}
using Fn=jboolean(*)(JNIEnv*,jclass,jobject,jobject);
static double timing(Fn fn,Bitmap&src,Bitmap&dst,unsigned n){
    JNIEnv env;
    auto t=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)assert(fn(&env,nullptr,&src,&dst));
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static void bench(){
    std::mt19937 rng(0xb884);
    for(unsigned w:{64u,128u,256u,512u,1024u,2048u,4096u}){
        unsigned h=w;
        for(unsigned pad:{0u,16u}){
            unsigned si=w*4+pad,so=w+pad;
            std::vector<uint8_t> src((size_t)si*h),a((size_t)so*h),b=a;
            for(auto& v:src)v=(uint8_t)rng();
            Bitmap inOld{{w,h,si,1},src.data()},outOld{{w,h,so,8},a.data()};
            Bitmap inNew{{w,h,si,1},src.data()},outNew{{w,h,so,8},b.data()};
            unsigned n=std::max(3u,std::min(5000u,8000000u/(w*h)));
            timing(baseline_alpha,inOld,outOld,2);timing(candidate_alpha,inNew,outNew,2);
            double l[7],r[7];
            for(int k=0;k<7;k++){
                if(k%2==0){l[k]=timing(baseline_alpha,inOld,outOld,n);r[k]=timing(candidate_alpha,inNew,outNew,n);}
                else{r[k]=timing(candidate_alpha,inNew,outNew,n);l[k]=timing(baseline_alpha,inOld,outOld,n);}
            }
            assert(a==b&&balanced(inOld,outOld)&&balanced(inNew,outNew));std::sort(l,l+7);std::sort(r,r+7);
            printf("%ux%u pad=%u: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,pad,l[3],r[3],l[3]/r[3]);
        }
    }
}
int main(int argc,char**argv){
    mode=argv[1];fixtures();
    bool gate=strcmp(mode,"native")==0||strcmp(mode,"mismatch")==0||strcmp(mode,"reject")==0;
    assert(gate?probes>0:probes==0);
#ifdef TEST_REJECT
    assert(rejects>0);
#endif
    printf("PASS %s: %llu complete exact owner/alpha decisions, %llu output bytes incl guard\n",
           mode,(unsigned long long)cases,(unsigned long long)bytes);
    if(argc>2&&strcmp(mode,"native")==0)bench();
}
"""
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cc=os.environ.get("CXX","c++")
    rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="image-alpha-owner-") as d:
        tmp=Path(d)
        (tmp/"base.cpp").write_text(COMMON+BODY.replace(SYMBOL,"baseline_alpha"))
        (tmp/"candidate.cpp").write_text(COMMON+CURRENT.replace(SYMBOL,"candidate_alpha"))
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","alpha_owner",JNI/"yumi-core/src/image_alpha.rs","-o",tmp/"alpha.a"])
        run([cc,*flags,"-c",tmp/"base.cpp","-o",tmp/"base.o"])
        for mode in ("legacy","missing","mismatch","reject","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_ALPHA_EXPERIMENT=1"]
            linked=mode in ("native","mismatch")
            testdefs=["-DTEST_LINKED"] if linked else ["-DTEST_REJECT"] if mode=="reject" else []
            libs=["-Wl,--whole-archive",tmp/"alpha.a","-Wl,--no-whole-archive","-ldl","-lpthread","-lm"] if linked else []
            run([cc,*flags,*defs,*testdefs,tmp/"candidate.cpp",tmp/"main.cpp",tmp/"base.o",*libs,"-o",tmp/"test"])
            run([tmp/"test",mode]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
