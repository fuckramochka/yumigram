#!/usr/bin/env python3
"""Exact legacy local RGB multiply LUT/loop vs verified fixed-point Rust FFI."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE=subprocess.check_output(["git","show",f"{BASE}:TMessagesProj/jni/image.cpp"],cwd=ROOT,text=True)
symbol="Java_org_telegram_messenger_Utilities_applyMultiply"
BODY=SOURCE[SOURCE.rfind('extern "C"',0,SOURCE.index(symbol)):
            SOURCE.index('extern "C"',SOURCE.index(symbol))]
LUT=BODY[BODY.index("    const float f ="):BODY.index("    const auto *src")]
LOOP=BODY[BODY.index("    for (uint32_t y ="):BODY.index("    AndroidBitmap_unlockPixels(env, outputBitmap);",BODY.index("    for (uint32_t y ="))]
COMMON=r"""
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <algorithm>
#include <random>
#include <vector>
#include "yumi-core/include/yumi_image_multiply.h"
"""
WRAP=r"""
struct Info{uint32_t width,height,stride;};
static bool matches_lut(const uint8_t lut[256],uint32_t n){
    for(uint32_t i=0;i<256;i++){
        if(((i*n+32768)>>16)!=lut[i])return false;
    }
    return true;
}
static bool verified_multiplier(float factor,float f,const uint8_t lut[256],uint32_t& n){
    uint32_t bits;memcpy(&bits,&factor,sizeof(bits));
    if((bits&0x7f800000u)==0x7f800000u)return false;
    n=static_cast<uint32_t>(f*65536.0f+0.5f);
    if(n>65536)return false;
    if(matches_lut(lut,n))return true;
    if(n>0&&matches_lut(lut,n-1)){n--;return true;}
    if(n<65536&&matches_lut(lut,n+1)){n++;return true;}
    return false;
}
extern "C" bool check_lut(float factor){
"""+LUT+r"""
    uint32_t n;
    return verified_multiplier(factor,f,lut,n);
}
extern "C" void legacy_multiply(const uint8_t*src,uint8_t*dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so,float factor){
    Info inInfo{w,h,si},outInfo{w,h,so};
"""+LUT+LOOP+r"""
}
extern "C" int rust_multiply(const uint8_t*src,uint8_t*dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so,float factor){
    Info inInfo{w,h,si},outInfo{w,h,so};
"""+LUT+r"""
    uint32_t n;
    if(verified_multiplier(factor,f,lut,n)&&
       yumi_core_rgba_multiply_v1(src,(size_t)(h-1)*si+w*4,dst,(size_t)(h-1)*so+w*4,w,h,si,so,n)==0)return 1;
"""+LOOP+r"""
    return 0;
}
"""
HARNESS=r"""
extern "C" bool check_lut(float);
extern "C" void legacy_multiply(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,float);
extern "C" int rust_multiply(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,float);
static size_t cases=0,hits=0;static uint64_t bytes=0;
static void verify(unsigned w,unsigned h,unsigned si,unsigned so,float factor,unsigned seed){
    std::vector<uint8_t>src((size_t)si*h),a((size_t)so*h+16,0x6e),b=a;
    std::mt19937 rng(seed);
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        unsigned p=y*si+x*4;src[p]=x;src[p+1]=255-x;src[p+2]=x^0x5a;src[p+3]=rng();
    }
    auto same=src;
    legacy_multiply(src.data(),a.data(),w,h,si,so,factor);
    hits+=rust_multiply(src.data(),b.data(),w,h,si,so,factor);
    assert(a==b&&src==same);
    cases++;bytes+=a.size();
}
static void fixtures(){
    size_t covered=0;
    for(unsigned i=0;i<=65535;i++)covered+=check_lut((float)i/65535.0f);
    printf("LUT representable coverage: %zu / 65536 UI-quantized factors\n",covered);
    for(unsigned i=0;i<=20000;i++){
        verify(259,1,259*4+8,259*4+16,(float)i/20000.0f,i);
    }
    std::mt19937 rng(0x41836);
    for(unsigned i=0;i<400;i++){
        unsigned w=1+rng()%511,h=1+rng()%129,si=w*4+(rng()%8)*4,so=w*4+(rng()%8)*4;
        float factor=(float)(rng()%20000)/10000.0f-0.5f;
        verify(w,h,si,so,factor,i);
    }
    for(float f:{-2.f,0.f,.125f,.25f,.5f,.75f,1.f,2.f}){
        for(unsigned w:{16u,64u,256u,1024u})verify(w,w,w*4,w*4,f,w);
    }
    printf("PASS %zu exact LUT/FixedPoint output cases (%zu accepted /%zu fallback), %llu bytes incl guards\n",
           cases,hits,cases-hits,(unsigned long long)bytes);
}
static double time_old(std::vector<uint8_t>&src,std::vector<uint8_t>&dst,unsigned w,unsigned h,unsigned s,float f,unsigned n){
    auto t=std::chrono::steady_clock::now();for(unsigned i=0;i<n;i++)legacy_multiply(src.data(),dst.data(),w,h,s,s,f);
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static double time_new(std::vector<uint8_t>&src,std::vector<uint8_t>&dst,unsigned w,unsigned h,unsigned s,float f,unsigned n){
    auto t=std::chrono::steady_clock::now();for(unsigned i=0;i<n;i++)assert(rust_multiply(src.data(),dst.data(),w,h,s,s,f));
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static void bench(){
    std::mt19937 rng(58391);
    for(unsigned w:{64u,256u,1024u})for(float f:{0.f,.25f,.5f,.75f,1.f}){
        assert(check_lut(f));unsigned h=w,s=w*4,n=std::max(8u,std::min(5000u,5000000u/(w*h)));
        std::vector<uint8_t>src((size_t)s*h),a((size_t)s*h),b=a;for(auto &p:src)p=rng();
        time_old(src,a,w,h,s,f,1);time_new(src,b,w,h,s,f,1);
        double l[7],r[7];for(unsigned k=0;k<7;k++){
            if(k%2==0){l[k]=time_old(src,a,w,h,s,f,n);r[k]=time_new(src,b,w,h,s,f,n);}
            else{r[k]=time_new(src,b,w,h,s,f,n);l[k]=time_old(src,a,w,h,s,f,n);}
        }
        assert(a==b);std::sort(l,l+7);std::sort(r,r+7);
        printf("%ux%u factor %.2f: C++ %.3f us; candidate %.3f us; %.2fx\n",w,h,f,l[3],r[3],l[3]/r[3]);
    }
}
int main(int argc,char**){fixtures();if(argc>1)bench();}
"""
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cxx=os.environ.get("CXX","c++")
    rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="rgba-multiply-") as d:
        tmp=Path(d)
        (tmp/"wrap.cpp").write_text(COMMON+WRAP)
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","multiply_r8",JNI/"yumi-core/src/image_multiply.rs","-o",tmp/"multiply.a"])
        run([cxx,*flags,tmp/"wrap.cpp",tmp/"main.cpp","-Wl,--whole-archive",tmp/"multiply.a","-Wl,--no-whole-archive",
             "-ldl","-lpthread","-lm","-o",tmp/"test"])
        run([tmp/"test"]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
