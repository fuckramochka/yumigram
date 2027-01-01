#!/usr/bin/env python3
"""Exact real C++ alpha inversion JNI owner vs R7 synthetic host bitmap fixture."""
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
SYMBOL="Java_org_telegram_messenger_Utilities_applyAlphaInvert"
def extract(s):
    start=s.index("static void build_intensity_lut")
    end=s.index("// ---------------------------------------------------------------------------\n// Kotlin: external fun applyMultiply",s.index(SYMBOL,start))
    return s[start:end]
BODY=extract(BASELINE);CURRENT=extract((ROOT/SOURCE).read_text())
COMMON=r"""
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <random>
#include <vector>
#include <algorithm>
#include <climits>
#define JNIEXPORT
#define JNICALL
using jclass=void*;using jboolean=bool;using jint=int32_t;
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
#include "yumi-core/include/yumi_image_alpha_invert.h"
"""
HARNESS=r"""
static const char* mode;static unsigned probes=0;
#if defined(TEST_LINKED)||defined(TEST_REJECT)
extern "C" uint32_t yumi_core_abi_version(){probes++;return strcmp(mode,"mismatch")==0?2:1;}
#endif
#ifdef TEST_REJECT
static unsigned rejects=0;
extern "C" int32_t yumi_core_alpha_invert_v1(const uint8_t*,size_t,uint8_t*,size_t,uint32_t,uint32_t,size_t,size_t,uint32_t,uint32_t,uint32_t){
    rejects++;return -1;
}
#endif
extern "C" jboolean baseline_invert(JNIEnv*,jclass,jobject,jobject,jint);
extern "C" jboolean candidate_invert(JNIEnv*,jclass,jobject,jobject,jint);
static uint64_t cases=0,bytes=0;
static unsigned format(unsigned bpp){return bpp==1?8:1;}
static bool balanced(Bitmap&a,Bitmap&b){return a.locks==a.unlocks&&b.locks==b.unlocks;}
static void verify(unsigned w,unsigned h,unsigned sb,unsigned db,unsigned si,unsigned so,int intensity,unsigned seed){
    std::vector<uint8_t>src((size_t)si*h),a((size_t)so*h+16,0x6e),b=a;
    std::mt19937 rng(seed);
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        unsigned offset=y*si+x*sb;
        for(unsigned k=0;k<sb;k++)src[offset+k]=rng();
        src[offset+sb-1]=(uint8_t)x;
    }
    auto saved=src;
    Bitmap inOld{{w,h,si,format(sb)},src.data()},outOld{{w,h,so,format(db)},a.data()};
    Bitmap inNew{{w,h,si,format(sb)},src.data()},outNew{{w,h,so,format(db)},b.data()};JNIEnv env;
    auto old=baseline_invert(&env,nullptr,&inOld,&outOld,intensity);
    auto now=candidate_invert(&env,nullptr,&inNew,&outNew,intensity);
    assert(old&&now&&a==b&&src==saved&&balanced(inOld,outOld)&&balanced(inNew,outNew));
    assert(inOld.locks==inNew.locks&&outOld.locks==outNew.locks);
    cases++;bytes+=a.size();
}
static void invalid(){
    alignas(4) uint8_t src[1024]={0},dst[1024];memset(dst,0x77,1024);
    Bitmap a{{16,16,64,1},src},b{{16,16,64,1},dst};JNIEnv env;
    assert(!candidate_invert(&env,nullptr,nullptr,&b,255));
    assert(!candidate_invert(&env,nullptr,&a,nullptr,255));
    assert(!candidate_invert(&env,nullptr,&a,&a,255));
    for(unsigned k=0;k<11;k++){
        Bitmap in=a,out=b;
        switch(k){
            case 0:in.info_err=-1;break;
            case 1:out.info_err=-1;break;
            case 2:in.info.format=77;break;
            case 3:out.info.format=77;break;
            case 4:in.info.stride=63;break;
            case 5:out.info.stride=63;break;
            case 6:out.info.width=15;break;
            case 7:in.lock_err=-1;break;
            case 8:out.lock_err=-1;break;
            case 9:in.info.width=0x40000001u;out.info.width=in.info.width;break;
            case 10:out.info.stride=65;break;
        }
        assert(!candidate_invert(&env,nullptr,&in,&out,255)&&balanced(in,out));cases++;
    }
    for(unsigned k=0;k<4;k++){
        Bitmap in=a,out=b;
        if(k==0)in.pixels=nullptr;
        if(k==1)out.pixels=nullptr;
        if(k==2)out.pixels=src+4;
        if(k==3)out.pixels=dst+1;
        assert(!candidate_invert(&env,nullptr,&in,&out,255)&&balanced(in,out));cases++;
    }
    for(auto b:dst)assert(b==0x77);for(auto b:src)assert(b==0);
}
static void fixtures(){
    for(unsigned sb:{1u,4u})for(unsigned db:{1u,4u}){
        for(int intensity=0;intensity<256;intensity++){
            verify(256,2,sb,db,256*sb,256*db,intensity,77);
            verify(259,3,sb,db,259*sb+16,259*db+16,intensity,89);
        }
        std::mt19937 rng(82173);
        for(unsigned k=0;k<180;k++){
            unsigned w=1+rng()%511,h=1+rng()%129,intensity=rng()%256;
            unsigned si=w*sb+(rng()%8)*4,so=w*db+(rng()%8)*4;
            verify(w,h,sb,db,si,so,intensity,k);
        }
        for(unsigned w:{64u,128u,256u,512u,1024u}){
            verify(w,w,sb,db,w*sb,w*db,255,w);
            verify(w,w,sb,db,w*sb+16,w*db+16,128,w);
        }
        auto before=probes;
        for(int intensity:{INT_MIN,-1,256,INT_MAX}){
            verify(32,32,sb,db,32*sb,32*db,intensity,82);
        }
        assert(probes==before);
    }
    auto before=probes;
    verify(4,4,4,1,16,4,255,3);assert(probes==before);
    verify(4097,4096,1,1,4097,4097,255,4);assert(probes==before);
    verify(4096,4096,1,1,4096,4096,255,5);
    invalid();
}
using Fn=jboolean(*)(JNIEnv*,jclass,jobject,jobject,jint);
static double time(Fn fn,Bitmap& src,Bitmap& dst,int intensity,unsigned n){
    JNIEnv env;
    auto t=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)assert(fn(&env,nullptr,&src,&dst,intensity));
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static void bench(){
    std::mt19937 rng(58391);
    for(unsigned w:{64u,256u,1024u})for(unsigned sb:{1u,4u})for(unsigned db:{1u,4u})for(int intensity:{128,255}){
        unsigned h=w,si=w*sb,so=w*db,n=std::max(8u,std::min(5000u,5000000u/(w*h)));
        std::vector<uint8_t>src((size_t)si*h),a((size_t)so*h),b=a;for(auto&v:src)v=rng();
        Bitmap inOld{{w,h,si,format(sb)},src.data()},outOld{{w,h,so,format(db)},a.data()};
        Bitmap inNew{{w,h,si,format(sb)},src.data()},outNew{{w,h,so,format(db)},b.data()};
        time(baseline_invert,inOld,outOld,intensity,2);time(candidate_invert,inNew,outNew,intensity,2);
        double l[7],r[7];
        for(unsigned k=0;k<7;k++){
            if(k%2==0){l[k]=time(baseline_invert,inOld,outOld,intensity,n);r[k]=time(candidate_invert,inNew,outNew,intensity,n);}
            else{r[k]=time(candidate_invert,inNew,outNew,intensity,n);l[k]=time(baseline_invert,inOld,outOld,intensity,n);}
        }
        assert(a==b&&balanced(inOld,outOld)&&balanced(inNew,outNew));std::sort(l,l+7);std::sort(r,r+7);
        printf("%ux%u %u->%u intensity %d: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,sb,db,intensity,l[3],r[3],l[3]/r[3]);
    }
}
int main(int argc,char**argv){
    mode=argv[1];fixtures();
    bool gate=strcmp(mode,"native")==0||strcmp(mode,"mismatch")==0||strcmp(mode,"reject")==0;
    assert(gate?probes>0:probes==0);
#ifdef TEST_REJECT
    assert(rejects>0);
#endif
    printf("PASS %s: %llu exact owner/mask cases, %llu output bytes incl guards\n",mode,(unsigned long long)cases,(unsigned long long)bytes);
    if(argc>2&&strcmp(mode,"native")==0)bench();
}
"""
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cc=os.environ.get("CXX","c++");rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="alpha-invert-owner-") as d:
        tmp=Path(d)
        (tmp/"base.cpp").write_text(COMMON+BODY.replace(SYMBOL,"baseline_invert"))
        (tmp/"candidate.cpp").write_text(COMMON+CURRENT.replace(SYMBOL,"candidate_invert"))
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","alpha_invert_owner",JNI/"yumi-core/src/image_alpha_invert.rs","-o",tmp/"alpha.a"])
        run([cc,*flags,"-c",tmp/"base.cpp","-o",tmp/"base.o"])
        for mode in ("legacy","missing","mismatch","reject","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_ALPHA_INVERT_EXPERIMENT=1"]
            linked=mode in ("native","mismatch")
            testdefs=["-DTEST_LINKED"] if linked else ["-DTEST_REJECT"] if mode=="reject" else []
            libs=["-Wl,--whole-archive",tmp/"alpha.a","-Wl,--no-whole-archive","-ldl","-lpthread","-lm"] if linked else []
            run([cc,*flags,*defs,*testdefs,tmp/"candidate.cpp",tmp/"main.cpp",tmp/"base.o",*libs,"-o",tmp/"test"])
            run([tmp/"test",mode]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
