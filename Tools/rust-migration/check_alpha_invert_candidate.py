#!/usr/bin/env python3
"""Exact C LUT alpha-invert loops vs candidate Rust SIMD C ABI, synthetic masks."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE=subprocess.check_output(["git","show",f"{BASE}:TMessagesProj/jni/image.cpp"],cwd=ROOT,text=True)
start=SOURCE.index("static void build_intensity_lut")
end=SOURCE.index("// ---------------------------------------------------------------------------\n// JNI entry point",start)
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
#include "yumi-core/include/yumi_image_alpha_invert.h"
"""
WRAP=r"""
extern "C" void legacy_invert(const uint8_t* src,uint8_t* dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so,uint32_t sb,uint32_t db,uint32_t intensity){
    uint32_t lut[256];build_intensity_lut(lut,intensity);
    if(db==1){
        uint8_t lut8[256];for(unsigned i=0;i<256;i++)lut8[i]=(uint8_t)(lut[i]>>24);
        if(sb==4)process_rgba8888_to_a8(src,dst,w,h,si,so,lut8);
        else process_alpha8_to_a8(src,dst,w,h,si,so,lut8);
    }else if(sb==4)process_rgba8888(src,dst,w,h,si,so,lut);
    else process_alpha8(src,dst,w,h,si,so,lut);
}
extern "C" void rust_invert(const uint8_t*src,uint8_t*dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so,uint32_t sb,uint32_t db,uint32_t intensity){
    auto status=yumi_core_alpha_invert_v1(src,(size_t)(h-1)*si+w*sb,dst,(size_t)(h-1)*so+w*db,w,h,si,so,sb,db,intensity);
    assert(status==0);
}
"""
HARNESS=r"""
extern "C" void legacy_invert(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t);
extern "C" void rust_invert(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t);
static size_t cases=0;static uint64_t bytes=0;
static void verify(unsigned w,unsigned h,unsigned sb,unsigned db,unsigned si,unsigned so,unsigned intensity,unsigned seed){
    std::vector<uint8_t> src((size_t)si*h),a((size_t)so*h+16,0x6e),b=a;
    std::mt19937 rng(seed);
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        unsigned offset=y*si+x*sb;
        for(unsigned k=0;k<sb;k++)src[offset+k]=rng();
        src[offset+sb-1]=(uint8_t)x;
    }
    auto same=src;
    legacy_invert(src.data(),a.data(),w,h,si,so,sb,db,intensity);
    rust_invert(src.data(),b.data(),w,h,si,so,sb,db,intensity);
    assert(a==b&&src==same);cases++;bytes+=a.size();
}
static void fixtures(){
    for(unsigned sb:{1u,4u})for(unsigned db:{1u,4u}){
        for(unsigned intensity=0;intensity<256;intensity++){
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
    }
    alignas(4) uint8_t in[64]={0},out[64];memset(out,0x6e,64);
    assert(yumi_core_alpha_invert_v1(in,16,out,16,4,4,4,4,1,1,256)==-1);
    assert(yumi_core_alpha_invert_v1(in,16,out,16,4,4,4,4,2,1,1)==-1);
    assert(yumi_core_alpha_invert_v1(in,15,out,16,4,4,4,4,1,1,1)==-1);
    assert(yumi_core_alpha_invert_v1(in,16,in,16,4,4,4,4,1,1,1)==-1);
    for(auto b:out)assert(b==0x6e);
}
using Fn=void(*)(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t,uint32_t);
static double time(Fn fn,std::vector<uint8_t>&src,std::vector<uint8_t>&dst,
              unsigned w,unsigned h,unsigned si,unsigned so,unsigned sb,unsigned db,unsigned intensity,unsigned n){
    auto t=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)fn(src.data(),dst.data(),w,h,si,so,sb,db,intensity);
    return std::chrono::duration<double,std::micro>(std::chrono::steady_clock::now()-t).count()/n;
}
static void bench(){
    std::mt19937 rng(58391);
    for(unsigned w:{64u,256u,1024u})for(unsigned sb:{1u,4u})for(unsigned db:{1u,4u})for(unsigned intensity:{128u,255u}){
        unsigned h=w,si=w*sb,so=w*db,n=std::max(8u,std::min(5000u,5000000u/(w*h)));
        std::vector<uint8_t> src((size_t)si*h),a((size_t)so*h),b=a;
        for(auto&v:src)v=rng();
        time(legacy_invert,src,a,w,h,si,so,sb,db,intensity,1);
        time(rust_invert,src,b,w,h,si,so,sb,db,intensity,1);
        double l[7],r[7];
        for(unsigned k=0;k<7;k++){
            if(k%2==0){l[k]=time(legacy_invert,src,a,w,h,si,so,sb,db,intensity,n);r[k]=time(rust_invert,src,b,w,h,si,so,sb,db,intensity,n);}
            else{r[k]=time(rust_invert,src,b,w,h,si,so,sb,db,intensity,n);l[k]=time(legacy_invert,src,a,w,h,si,so,sb,db,intensity,n);}
        }
        assert(a==b);std::sort(l,l+7);std::sort(r,r+7);
        printf("%ux%u %u->%u intensity %u: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,sb,db,intensity,l[3],r[3],l[3]/r[3]);
    }
}
int main(int argc,char**){
    fixtures();printf("PASS %zu exact LUT vs Rust cases, %llu output bytes incl guards\n",cases,(unsigned long long)bytes);
    if(argc>1)bench();
}
"""
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cc=os.environ.get("CXX","c++")
    rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="alpha-invert-") as d:
        tmp=Path(d)
        (tmp/"wrap.cpp").write_text(COMMON+BODY+WRAP)
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(args):subprocess.run([str(a) for a in args],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","alpha_invert_candidate",JNI/"yumi-core/src/image_alpha_invert.rs","-o",tmp/"alpha.a"])
        run([cc,*flags,tmp/"wrap.cpp",tmp/"main.cpp","-Wl,--whole-archive",tmp/"alpha.a","-Wl,--no-whole-archive",
             "-ldl","-lpthread","-lm","-o",tmp/"test"])
        run([tmp/"test"]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
