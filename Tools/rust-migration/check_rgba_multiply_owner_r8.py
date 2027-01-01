#!/usr/bin/env python3
"""Exact legacy/current applyMultiply owner vs fixed-point Rust, host pixels."""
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
SYMBOL="Java_org_telegram_messenger_Utilities_applyMultiply"
MARK="#if defined(YUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT) && YUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT"
def extract(s,current=False):
    point=s.index(SYMBOL)
    start=s.rfind('extern "C"',0,point)
    if current: start=s.rfind(MARK,0,start)
    return s[start:s.index('extern "C"',point)]
BODY=extract(BASELINE);CURRENT=extract((ROOT/SOURCE).read_text(),True)
LUT=BODY[BODY.index("    const float f ="):BODY.index("    const auto *src")]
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
#include <cfloat>
#define JNIEXPORT
#define JNICALL
using jclass=void*;using jboolean=bool;using jfloat=float;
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
#include "yumi-core/include/yumi_image_multiply.h"
"""
LUT_PROBE=r"""
extern "C" bool candidate_lut_possible(float factor){
#if defined(YUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT) && YUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT
"""+LUT+r"""
    uint32_t multiplier=0;
    return rgbaMultiplyVerified(factor,f,lut,multiplier);
#else
    return false;
#endif
}
"""
HARNESS=r"""
static const char* mode;static uint64_t probes=0,rustCalls=0;
#if defined(TEST_LINKED)||defined(TEST_REJECT)
extern "C" uint32_t yumi_core_abi_version(){probes++;return strcmp(mode,"mismatch")==0?2:1;}
#endif
#ifdef TEST_LINKED
extern "C" int32_t actual_rgba_multiply_v1(const uint8_t*,size_t,uint8_t*,size_t,uint32_t,uint32_t,size_t,size_t,uint32_t);
extern "C" int32_t yumi_core_rgba_multiply_v1(const uint8_t*src,size_t sl,uint8_t*dst,size_t dl,uint32_t w,uint32_t h,size_t si,size_t so,uint32_t n){
    rustCalls++;return actual_rgba_multiply_v1(src,sl,dst,dl,w,h,si,so,n);
}
#endif
#ifdef TEST_REJECT
extern "C" int32_t yumi_core_rgba_multiply_v1(const uint8_t*,size_t,uint8_t*,size_t,uint32_t,uint32_t,size_t,size_t,uint32_t){
    rustCalls++;return -1;
}
#endif
extern "C" jboolean baseline_multiply(JNIEnv*,jclass,jobject,jobject,jfloat);
extern "C" jboolean candidate_multiply(JNIEnv*,jclass,jobject,jobject,jfloat);
extern "C" bool candidate_lut_possible(float);
static uint64_t cases=0,bytes=0;
static bool balanced(Bitmap&a,Bitmap&b){return a.locks==a.unlocks&&b.locks==b.unlocks;}
static void verify(unsigned w,unsigned h,unsigned si,unsigned so,float factor,unsigned seed){
    std::vector<uint8_t>src((size_t)si*h),a((size_t)so*h+16,0x6f),b=a;
    std::mt19937 rng(seed);
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        unsigned p=y*si+x*4;src[p]=x;src[p+1]=255-x;src[p+2]=x^0x5a;src[p+3]=rng();
    }
    auto saved=src;
    Bitmap inOld{{w,h,si,1},src.data()},outOld{{w,h,so,1},a.data()};
    Bitmap inNew{{w,h,si,1},src.data()},outNew{{w,h,so,1},b.data()};JNIEnv env;
    auto old=baseline_multiply(&env,nullptr,&inOld,&outOld,factor);
    auto now=candidate_multiply(&env,nullptr,&inNew,&outNew,factor);
    assert(old&&now&&a==b&&src==saved&&balanced(inOld,outOld)&&balanced(inNew,outNew));
    assert(inOld.locks==inNew.locks&&outOld.locks==outNew.locks);
    cases++;bytes+=a.size();
}
static void invalid(){
    alignas(4) uint8_t src[1024]={0},dst[1024];memset(dst,0x77,1024);
    Bitmap a{{16,16,64,1},src},b{{16,16,64,1},dst};JNIEnv env;
    assert(!candidate_multiply(&env,nullptr,nullptr,&b,.5f));
    assert(!candidate_multiply(&env,nullptr,&a,nullptr,.5f));
    assert(!candidate_multiply(&env,nullptr,&a,&a,.5f));
    for(unsigned k=0;k<10;k++){
        Bitmap in=a,out=b;
        switch(k){
            case 0:in.info_err=-1;break;case 1:out.info_err=-1;break;
            case 2:in.info.format=8;break;case 3:out.info.format=8;break;
            case 4:in.info.stride=63;break;case 5:out.info.stride=63;break;
            case 6:out.info.width=15;break;case 7:in.lock_err=-1;break;
            case 8:out.lock_err=-1;break;
            case 9:in.info.width=0x40000001u;out.info.width=in.info.width;break;
        }
        assert(!candidate_multiply(&env,nullptr,&in,&out,.5f)&&balanced(in,out));cases++;
    }
    for(unsigned k=0;k<3;k++){
        Bitmap in=a,out=b;
        if(k==0)in.pixels=nullptr;
        if(k==1)out.pixels=nullptr;
        if(k==2)out.pixels=src+4;
        assert(!candidate_multiply(&env,nullptr,&in,&out,.5f)&&balanced(in,out));cases++;
    }
    for(auto c:dst)assert(c==0x77);for(auto c:src)assert(c==0);
}
static float neighboring(float f,int delta){
    uint32_t bits;memcpy(&bits,&f,4);bits+=delta;memcpy(&f,&bits,4);return f;
}
static void fixtures(){
    for(unsigned i=0;i<=20000;i++)verify(259,1,259*4+8,259*4+16,(float)i/20000.0f,i);
    for(unsigned divisor=1;divisor<=255;divisor++){
        for(unsigned k=0;k<divisor;k+=17){
            float f=(k+.5f)/divisor;
            for(int d=-1;d<=1;d++)verify(256,1,1024,1024,neighboring(f,d),k);
        }
    }
    std::mt19937 rng(0x41836);
    for(unsigned i=0;i<400;i++){
        unsigned w=1+rng()%511,h=1+rng()%129,si=w*4+(rng()%8)*4,so=w*4+(rng()%8)*4;
        float factor=(float)(rng()%20000)/10000.0f-0.5f;
        verify(w,h,si,so,factor,i);
    }
    for(float f:{-FLT_MAX,-2.f,0.f,.125f,.25f,.5f,.75f,1.f,2.f,FLT_MAX}){
        for(unsigned w:{16u,64u,256u,1024u})verify(w,w,w*4,w*4,f,w);
    }
    // Valid tiny and oversized fallback, without ABI probe.
    auto before=probes;verify(4,4,16,16,.5f,3);assert(probes==before);
    verify(4097,4096,4097*4,4097*4,.5f,4);assert(probes==before);
    invalid();
    bool linked=strcmp(mode,"native")==0||strcmp(mode,"reject")==0;
    if(linked){
        uint64_t n=rustCalls;verify(64,64,256,256,.5f,22);assert(rustCalls==n+1);
        float rejected=0.f;bool found=false;
        for(unsigned i=1;i<65536;i++)if(!candidate_lut_possible((float)i/65535.f)){
            rejected=(float)i/65535.f;found=true;break;
        }
        assert(found);
        n=rustCalls;verify(64,64,256,256,rejected,23);assert(rustCalls==n);
    }
}
using Fn=jboolean(*)(JNIEnv*,jclass,jobject,jobject,jfloat);
static double time(Fn fn,Bitmap&src,Bitmap&dst,float factor,unsigned n){
    JNIEnv env;auto t=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)assert(fn(&env,nullptr,&src,&dst,factor));
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static void bench(){
    std::mt19937 rng(58391);
    for(unsigned w:{64u,256u,1024u})for(float f:{0.f,.25f,.5f,.75f,1.f}){
        assert(candidate_lut_possible(f));unsigned h=w,s=w*4,n=std::max(8u,std::min(5000u,5000000u/(w*h)));
        std::vector<uint8_t>src((size_t)s*h),a((size_t)s*h),b=a;for(auto&p:src)p=rng();
        Bitmap i0{{w,h,s,1},src.data()},o0{{w,h,s,1},a.data()},i1{{w,h,s,1},src.data()},o1{{w,h,s,1},b.data()};
        time(baseline_multiply,i0,o0,f,1);time(candidate_multiply,i1,o1,f,1);
        double l[7],r[7];for(unsigned k=0;k<7;k++){
            if(k%2==0){l[k]=time(baseline_multiply,i0,o0,f,n);r[k]=time(candidate_multiply,i1,o1,f,n);}
            else{r[k]=time(candidate_multiply,i1,o1,f,n);l[k]=time(baseline_multiply,i0,o0,f,n);}
        }
        assert(a==b&&balanced(i0,o0)&&balanced(i1,o1));std::sort(l,l+7);std::sort(r,r+7);
        printf("%ux%u factor %.2f: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,f,l[3],r[3],l[3]/r[3]);
    }
}
int main(int argc,char**argv){
    mode=argv[1];fixtures();
    bool gated=strcmp(mode,"native")==0||strcmp(mode,"mismatch")==0||strcmp(mode,"reject")==0;
    assert(gated?probes>0:probes==0);
    if(strcmp(mode,"native")==0||strcmp(mode,"reject")==0)assert(rustCalls>0);else assert(rustCalls==0);
    printf("PASS %s: %llu exact owner cases, %llu output bytes incl guards, %llu native call attempts\n",
           mode,(unsigned long long)cases,(unsigned long long)bytes,(unsigned long long)rustCalls);
    if(strcmp(mode,"native")==0){
        size_t covered=0;for(unsigned i=0;i<65536;i++)covered+=candidate_lut_possible((float)i/65535.f);
        printf("Actual owner LUT helper: %zu / 65536 UI-quantized factors accepted\n",covered);
        if(argc>2)bench();
    }
}
"""
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cc=os.environ.get("CXX","c++");rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="multiply-owner-r8-") as d:
        tmp=Path(d)
        (tmp/"base.cpp").write_text(COMMON+BODY.replace(SYMBOL,"baseline_multiply"))
        (tmp/"candidate.cpp").write_text(COMMON+CURRENT.replace(SYMBOL,"candidate_multiply")+LUT_PROBE)
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        # Rename only the exported Rust symbol in the test archive so that
        # wrapper records actual calls and forwards into identical code.
        rs=(JNI/"yumi-core/src/image_multiply.rs").read_text().replace("fn yumi_core_rgba_multiply_v1(","fn actual_rgba_multiply_v1(")
        (tmp/"kernel.rs").write_text(rs)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","multiply_owner",tmp/"kernel.rs","-o",tmp/"multiply.a"])
        run([cc,*flags,"-c",tmp/"base.cpp","-o",tmp/"base.o"])
        for mode in ("legacy","missing","mismatch","reject","native"):
            defs=[] if mode=="legacy" else ["-DYUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT=1"]
            linked=mode in ("native","mismatch")
            testdefs=["-DTEST_LINKED"] if linked else ["-DTEST_REJECT"] if mode=="reject" else []
            libs=["-Wl,--whole-archive",tmp/"multiply.a","-Wl,--no-whole-archive","-ldl","-lpthread","-lm"] if linked else []
            run([cc,*flags,*defs,*testdefs,tmp/"candidate.cpp",tmp/"main.cpp",tmp/"base.o",*libs,"-o",tmp/"test"])
            run([tmp/"test",mode]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
