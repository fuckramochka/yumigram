#!/usr/bin/env python3
"""Exact C++ SoftLight owner/legacy LUT vs Rust partial-tint precomposition."""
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
SYMBOL="Java_org_telegram_messenger_Utilities_applySoftLight"
def extract(s):
    start=s.index("static uint8_t g_sl_lut")
    end=s.index("// ---------------------------------------------------------------------------",s.index("    return JNI_TRUE;",s.index(SYMBOL,start)))
    return s[start:end]
BODY=extract(BASELINE); CURRENT=extract((ROOT/SOURCE).read_text())
COMMON=r"""
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <random>
#include <vector>
#include <algorithm>
#include <mutex>
#include <cmath>
#define JNIEXPORT
#define JNICALL
using jclass=void*;using jboolean=bool;using jint=int32_t;
constexpr bool JNI_TRUE=true,JNI_FALSE=false;
struct AndroidBitmapInfo{uint32_t width,height,stride,format;};
constexpr int ANDROID_BITMAP_RESULT_SUCCESS=0,ANDROID_BITMAP_FORMAT_RGBA_8888=1;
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
#include "yumi-core/include/yumi_image_softlight.h"
"""
HARNESS=r"""
static const char*mode;
static uint64_t probes=0,rustCalls=0;
#if defined(TEST_LINKED)||defined(TEST_REJECT)
extern "C" uint32_t yumi_core_abi_version(){probes++;return strcmp(mode,"mismatch")==0?2:1;}
#endif
#ifdef TEST_LINKED
extern "C" int32_t actual_softlight_partial(const uint8_t*,size_t,uint8_t*,size_t,uint32_t,uint32_t,size_t,size_t,
                                            const uint8_t*,const uint8_t*,const uint8_t*,const uint8_t*,const uint8_t*);
extern "C" int32_t yumi_core_softlight_partial_v1(const uint8_t*src,size_t sl,uint8_t*dst,size_t dl,uint32_t w,uint32_t h,size_t si,size_t so,
    const uint8_t*r,const uint8_t*g,const uint8_t*b,const uint8_t*a,const uint8_t*iv){
    rustCalls++;return actual_softlight_partial(src,sl,dst,dl,w,h,si,so,r,g,b,a,iv);
}
#endif
#ifdef TEST_REJECT
extern "C" int32_t yumi_core_softlight_partial_v1(const uint8_t*,size_t,uint8_t*,size_t,uint32_t,uint32_t,size_t,size_t,
    const uint8_t*,const uint8_t*,const uint8_t*,const uint8_t*,const uint8_t*){rustCalls++;return -1;}
#endif
extern "C" jboolean baseline_soft(JNIEnv*,jclass,jobject,jobject,jint);
extern "C" jboolean candidate_soft(JNIEnv*,jclass,jobject,jobject,jint);
static uint64_t cases=0,bytes=0;
static bool balanced(Bitmap&a,Bitmap&b){return a.locks==a.unlocks&&b.locks==b.unlocks;}
static void verify(unsigned w,unsigned h,unsigned si,unsigned so,uint32_t color){
    std::vector<uint8_t>src((size_t)si*h),a((size_t)so*h+16,0x79),b=a;
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        size_t p=(size_t)y*si+x*4;
        src[p]=x+y;src[p+1]=255-x+y;src[p+2]=x^0x5a;src[p+3]=(x+y)^0xab;
    }
    auto saved=src;
    Bitmap i0{{w,h,si,1},src.data()},o0{{w,h,so,1},a.data()};
    Bitmap i1{{w,h,si,1},src.data()},o1{{w,h,so,1},b.data()};JNIEnv env;
    auto old=baseline_soft(&env,nullptr,&i0,&o0,color);
    auto now=candidate_soft(&env,nullptr,&i1,&o1,color);
    assert(old&&now&&a==b&&src==saved&&balanced(i0,o0)&&balanced(i1,o1));
    assert(i0.locks==i1.locks&&o0.locks==o1.locks);
    cases++;bytes+=a.size();
}
static void invalid(){
    alignas(4) uint8_t src[1024]={0},dst[1024];memset(dst,0x57,1024);
    Bitmap a{{16,16,64,1},src},b{{16,16,64,1},dst};JNIEnv env;
    assert(!candidate_soft(&env,nullptr,nullptr,&b,0x7f451123));
    assert(!candidate_soft(&env,nullptr,&a,nullptr,0x7f451123));
    assert(!candidate_soft(&env,nullptr,&a,&a,0x7f451123));
    for(unsigned k=0;k<10;k++){
        Bitmap in=a,out=b;
        switch(k){
            case 0:in.info_err=-1;break;case 1:out.info_err=-1;break;
            case 2:in.info.format=8;break;case 3:out.info.format=8;break;
            case 4:in.info.stride=63;break;case 5:out.info.stride=63;break;
            case 6:in.info.width=0x40000001u;out.info.width=in.info.width;break;
            case 7:out.info.height=15;break;case 8:in.lock_err=-1;break;case 9:out.lock_err=-1;break;
        }
        assert(!candidate_soft(&env,nullptr,&in,&out,0x7f451123)&&balanced(in,out));cases++;
    }
    for(unsigned k=0;k<3;k++){
        Bitmap in=a,out=b;
        if(k==0)in.pixels=nullptr;if(k==1)out.pixels=nullptr;if(k==2)out.pixels=src+4;
        assert(!candidate_soft(&env,nullptr,&in,&out,0x7f451123)&&balanced(in,out));cases++;
    }
    for(auto v:src)assert(v==0);for(auto v:dst)assert(v==0x57);
}
static void fixtures(){
    // Each possible partial tint alpha and source-color row, all 256
    // backdrop components. 4 rows meet production candidate threshold.
    for(unsigned a=1;a<255;a++)for(unsigned c=0;c<256;c++){
        verify(256,4,1024,1024,(a<<24)|(c<<16)|(c<<8)|c);
    }
    std::mt19937 r(0x58391);
    for(unsigned i=0;i<500;i++){
        unsigned w=1+r()%511,h=1+r()%129,si=w*4+(r()%8)*4,so=w*4+(r()%8)*4;
        uint32_t color=(r()&0xffffffffu);
        verify(w,h,si,so,color);
    }
    // Old transparent/opaque fast paths, tiny partial and oversized region
    // do not even probe optional ABI. Transparent must copy source alpha too.
    auto before=probes;
    for(unsigned a:{0u,255u})for(unsigned w:{1u,64u,256u})verify(w,w,w*4+8,w*4+12,(a<<24)|0x5431be);
    verify(1,1,4,4,0x7f5431be);
    verify(4097,4096,4097*4,4097*4,0x7f5431be);
    assert(probes==before);
    verify(4096,4096,4096*4,4096*4,0x7f5431be);
    invalid();
}
using Fn=jboolean(*)(JNIEnv*,jclass,jobject,jobject,jint);
static double timing(Fn fn,Bitmap&src,Bitmap&dst,uint32_t c,unsigned n){
    JNIEnv env;auto t=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)assert(fn(&env,nullptr,&src,&dst,c));
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static void bench(){
    std::mt19937 rng(4417);
    for(auto wh:{std::pair<unsigned,unsigned>{60,80},{256,256},{1024,1024}}){
        unsigned w=wh.first,h=wh.second,s=w*4,n=std::max(5u,std::min(4000u,6000000u/(w*h)));
        for(uint32_t a:{1u,127u,254u}){
            uint32_t c=(a<<24)|0x0078fc12;
            std::vector<uint8_t>src((size_t)s*h),old((size_t)s*h),now=old;for(auto &v:src)v=rng();
            Bitmap i0{{w,h,s,1},src.data()},o0{{w,h,s,1},old.data()},i1{{w,h,s,1},src.data()},o1{{w,h,s,1},now.data()};
            timing(baseline_soft,i0,o0,c,2);timing(candidate_soft,i1,o1,c,2);
            double l[7],r[7];
            for(unsigned i=0;i<7;i++){
                if(i%2==0){l[i]=timing(baseline_soft,i0,o0,c,n);r[i]=timing(candidate_soft,i1,o1,c,n);}
                else{r[i]=timing(candidate_soft,i1,o1,c,n);l[i]=timing(baseline_soft,i0,o0,c,n);}
            }
            assert(old==now&&balanced(i0,o0)&&balanced(i1,o1));std::sort(l,l+7);std::sort(r,r+7);
            printf("%ux%u alpha=%u: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,a,l[3],r[3],l[3]/r[3]);
        }
    }
}
int main(int argc,char**argv){
    mode=argv[1];fixtures();
    bool gate=strcmp(mode,"native")==0||strcmp(mode,"mismatch")==0||strcmp(mode,"reject")==0;
    assert(gate?probes>0:probes==0);
    if(strcmp(mode,"native")==0||strcmp(mode,"reject")==0)assert(rustCalls>65024);else assert(rustCalls==0);
    printf("PASS %s: %llu exact owner/tint cases, %llu bytes incl guards, %llu Rust call attempts\n",
           mode,(unsigned long long)cases,(unsigned long long)bytes,(unsigned long long)rustCalls);
    if(argc>2&&strcmp(mode,"native")==0)bench();
}
"""
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--bench",action="store_true")
    args=p.parse_args();cxx=os.environ.get("CXX","c++");rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="softlight-owner-r9-")as d:
        t=Path(d)
        (t/"base.cpp").write_text(COMMON+'extern "C" {\n'+BODY.replace(SYMBOL,"baseline_soft")+"}\n")
        (t/"candidate.cpp").write_text(COMMON+'extern "C" {\n'+CURRENT.replace(SYMBOL,"candidate_soft")+"}\n")
        (t/"main.cpp").write_text(COMMON+HARNESS)
        rs=(JNI/"yumi-core/src/image_softlight.rs").read_text().replace("fn yumi_core_softlight_partial_v1(","fn actual_softlight_partial(")
        (t/"kernel.rs").write_text(rs)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3","--crate-name","softlight_owner",t/"kernel.rs","-o",t/"soft.a"])
        run([cxx,*flags,"-c",t/"base.cpp","-o",t/"base.o"])
        for mode in ("legacy","missing","mismatch","reject","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_SOFTLIGHT_EXPERIMENT=1"]
            linked=mode in ("native","mismatch")
            testdefs=["-DTEST_LINKED"] if linked else ["-DTEST_REJECT"] if mode=="reject" else []
            libs=["-Wl,--whole-archive",t/"soft.a","-Wl,--no-whole-archive","-ldl","-lpthread","-lm"] if linked else []
            run([cxx,*flags,*defs,*testdefs,t/"candidate.cpp",t/"main.cpp",t/"base.o",*libs,"-o",t/"test"])
            run([t/"test",mode]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
