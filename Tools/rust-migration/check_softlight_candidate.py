#!/usr/bin/env python3
"""Original C++ soft-light LUT and partial-alpha scan vs exact Rust composition."""
import os
import argparse
from pathlib import Path
import subprocess
import tempfile
ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE=subprocess.check_output(["git","show",f"{BASE}:TMessagesProj/jni/image.cpp"],cwd=ROOT,text=True)
start=SOURCE.index("static uint8_t g_sl_lut")
end=SOURCE.index("// ---------------------------------------------------------------------------\n// JNI entry point",SOURCE.index("static void process_alpha",start))
BODY=SOURCE[start:end]
COMMON=r"""
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <algorithm>
#include <random>
#include <vector>
#include <mutex>
#include <cmath>
#include "yumi-core/include/yumi_image_softlight.h"
"""
WRAP=r"""
extern "C" void initialize_lut(){std::call_once(g_lut_flag,build_luts);}
extern "C" void legacy_soft(const uint8_t*src,uint8_t*dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so,uint32_t c){
    process_alpha(src,dst,w,h,si,so,(uint8_t)(c>>16),(uint8_t)(c>>8),(uint8_t)c,(uint8_t)(c>>24));
}
extern "C" void rust_soft(const uint8_t*src,uint8_t*dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so,uint32_t c){
    uint8_t a=c>>24, r=c>>16,g=c>>8,b=c;
    assert(yumi_core_softlight_partial_v1(src,(size_t)(h-1)*si+w*4,dst,(size_t)(h-1)*so+w*4,w,h,si,so,
        g_sl_lut[r],g_sl_lut[g],g_sl_lut[b],g_lerp_lut[a],g_lerp_lut[255-a])==0);
}
"""
HARNESS=r"""
extern "C" void initialize_lut();
extern "C" void legacy_soft(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t);
extern "C" void rust_soft(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t);
static uint64_t cases=0,bytes=0;
static void verify(unsigned w,unsigned h,unsigned si,unsigned so,uint32_t color){
    std::vector<uint8_t>src((size_t)si*h),a((size_t)so*h+16,0x79),b=a;
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        size_t p=(size_t)y*si+x*4;
        src[p]=x+y;src[p+1]=255-x+y;src[p+2]=x^0x5a;src[p+3]=255;
    }
    auto saved=src;
    legacy_soft(src.data(),a.data(),w,h,si,so,color);
    rust_soft(src.data(),b.data(),w,h,si,so,color);
    assert(a==b&&src==saved);cases++;bytes+=a.size();
}
static void fixtures(){
    for(unsigned a=1;a<255;a++)for(unsigned c=0;c<256;c++){
        verify(256,1,1024,1024,(a<<24)|(c<<16)|(c<<8)|c);
    }
    std::mt19937 r(0x58391);
    for(unsigned i=0;i<500;i++){
        unsigned w=1+r()%511,h=1+r()%129,si=w*4+(r()%8)*4,so=w*4+(r()%8)*4;
        uint32_t color=((1+r()%254)<<24)|(r()&0xffffff);
        verify(w,h,si,so,color);
    }
    printf("PASS %llu exact precomposed rows and mixed RGB cases, %llu output bytes incl guards\n",
           (unsigned long long)cases,(unsigned long long)bytes);
}
using Fn=void(*)(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t);
static double timing(Fn fn,std::vector<uint8_t>&src,std::vector<uint8_t>&dst,unsigned w,unsigned h,unsigned s,uint32_t c,unsigned n){
    auto start=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)fn(src.data(),dst.data(),w,h,s,s,c);
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-start).count()/n;
}
static void bench(){
    std::mt19937 rng(4417);
    for(auto wh:{std::pair<unsigned,unsigned>{60,80},{256,256},{1024,1024}}){
        unsigned w=wh.first,h=wh.second,s=w*4,n=std::max(5u,std::min(4000u,6000000u/(w*h)));
        for(uint32_t a:{1u,127u,254u}){
            uint32_t c=(a<<24)|0x0078fc12;
            std::vector<uint8_t>src((size_t)s*h),old((size_t)s*h),now=old;for(auto &b:src)b=rng();
            timing(legacy_soft,src,old,w,h,s,c,2);timing(rust_soft,src,now,w,h,s,c,2);
            double l[7],r[7];
            for(unsigned i=0;i<7;i++){
                if(i%2==0){l[i]=timing(legacy_soft,src,old,w,h,s,c,n);r[i]=timing(rust_soft,src,now,w,h,s,c,n);}
                else{r[i]=timing(rust_soft,src,now,w,h,s,c,n);l[i]=timing(legacy_soft,src,old,w,h,s,c,n);}
            }
            assert(old==now);std::sort(l,l+7);std::sort(r,r+7);
            printf("%ux%u alpha=%u: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,a,l[3],r[3],l[3]/r[3]);
        }
    }
}
int main(int argc,char**){initialize_lut();fixtures();if(argc>1)bench();}
"""
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--bench",action="store_true")
    args=p.parse_args()
    cxx=os.environ.get("CXX","c++");rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="softlight-candidate-")as d:
        tmp=Path(d)
        (tmp/"wrap.cpp").write_text(COMMON+BODY+WRAP)
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","softlight_candidate",JNI/"yumi-core/src/image_softlight.rs","-o",tmp/"soft.a"])
        run([cxx,*flags,tmp/"wrap.cpp",tmp/"main.cpp","-Wl,--whole-archive",tmp/"soft.a","-Wl,--no-whole-archive",
            "-ldl","-lpthread","-lm","-o",tmp/"test"])
        run([tmp/"test"]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
