#!/usr/bin/env python3
"""Benchmarks and byte-compares exact C alpha extraction loops and Rust buffer C ABI.

Synthetic local bitmap pixel buffers only; owner integration requires further
evidence. Includes one batched C ABI validation/dispatch. No Android timing.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
BASE="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SOURCE=subprocess.check_output(["git","show",f"{BASE}:TMessagesProj/jni/image.cpp"],cwd=ROOT,text=True)
start=SOURCE.index("static void extract_alpha_contiguous")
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
#include "yumi-core/include/yumi_image_alpha.h"
"""
WRAP=r"""
extern "C" void legacy_extract(const uint8_t* src,uint8_t* dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so){
    if(si==w*4&&so==w)extract_alpha_contiguous(src,dst,w,h);
    else extract_alpha_strided(src,dst,w,h,si,so);
}
extern "C" void rust_extract(const uint8_t* src,uint8_t* dst,uint32_t w,uint32_t h,uint32_t si,uint32_t so){
    auto result=yumi_core_extract_alpha_v1(src,(size_t)(h-1)*si+w*4,dst,(size_t)(h-1)*so+w,w,h,si,so);
    assert(result==0);
}
"""
HARNESS=r"""
extern "C" void legacy_extract(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t);
extern "C" void rust_extract(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t);
static size_t cases=0;
static uint64_t bytes=0;
static void verify(unsigned w,unsigned h,unsigned si,unsigned so,unsigned pattern){
    std::vector<uint8_t> src((size_t)si*h),a((size_t)so*h+16,0x9f),b=a;
    std::mt19937 rng(0x149b5+pattern);
    for(size_t i=0;i<src.size();i++)src[i]=pattern%3==0?(uint8_t)i:pattern%3==1?255:(uint8_t)rng();
    auto saved=src;
    legacy_extract(src.data(),a.data(),w,h,si,so);
    rust_extract(src.data(),b.data(),w,h,si,so);
    assert(src==saved&&a==b);
    bytes+=a.size();cases++;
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
    alignas(4) uint8_t input[64]={0};uint8_t output[16];memset(output,0x7a,16);
    assert(yumi_core_extract_alpha_v1(input,64,output,15,4,4,16,4)==-1);
    assert(yumi_core_extract_alpha_v1(input,64,output,16,4,4,15,4)==-1);
    assert(yumi_core_extract_alpha_v1(input,64,input,16,4,4,16,4)==-1);
    assert(yumi_core_extract_alpha_v1(input,64,output,16,4,0,16,4)==-1);
    assert(yumi_core_extract_alpha_v1(nullptr,64,output,16,4,4,16,4)==-1);
    for(auto v:output)assert(v==0x7a);
}
using Fn=void(*)(const uint8_t*,uint8_t*,uint32_t,uint32_t,uint32_t,uint32_t);
static double timing(Fn fn,std::vector<uint8_t>&src,std::vector<uint8_t>&dst,
                     unsigned w,unsigned h,unsigned si,unsigned so,unsigned n){
    auto t=std::chrono::steady_clock::now();
    for(unsigned i=0;i<n;i++)fn(src.data(),dst.data(),w,h,si,so);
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
            unsigned n=std::max(3u,std::min(5000u,8000000u/(w*h)));
            timing(legacy_extract,src,a,w,h,si,so,2);timing(rust_extract,src,b,w,h,si,so,2);
            double l[7],r[7];
            for(int k=0;k<7;k++){
                if(k%2==0){l[k]=timing(legacy_extract,src,a,w,h,si,so,n);r[k]=timing(rust_extract,src,b,w,h,si,so,n);}
                else{r[k]=timing(rust_extract,src,b,w,h,si,so,n);l[k]=timing(legacy_extract,src,a,w,h,si,so,n);}
            }
            assert(a==b);std::sort(l,l+7);std::sort(r,r+7);
            printf("%ux%u pad=%u: C++ %.3f us; Rust %.3f us; %.2fx\n",w,h,pad,l[3],r[3],l[3]/r[3]);
        }
    }
}
int main(int argc,char**){
    fixtures();
    printf("PASS %zu exact RGBA->alpha row/stride cases (%llu output bytes including guard padding)\n",
           cases,(unsigned long long)bytes);
    if(argc>1)bench();
}
"""
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bench",action="store_true")
    args=ap.parse_args()
    cc=os.environ.get("CXX","c++")
    rustc=os.environ.get("RUSTC","rustc")
    with tempfile.TemporaryDirectory(prefix="image-alpha-") as d:
        tmp=Path(d)
        (tmp/"wrap.cpp").write_text(COMMON+BODY+WRAP)
        (tmp/"main.cpp").write_text(COMMON+HARNESS)
        flags=["-std=c++17","-O2","-ffast-math","-funroll-loops","-fno-strict-aliasing","-fno-math-errno","-I",JNI]
        def run(cmd):subprocess.run([str(a) for a in cmd],check=True)
        run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3",
             "--crate-name","alpha_candidate",JNI/"yumi-core/src/image_alpha.rs","-o",tmp/"alpha.a"])
        run([cc,*flags,tmp/"wrap.cpp",tmp/"main.cpp","-Wl,--whole-archive",tmp/"alpha.a","-Wl,--no-whole-archive",
             "-ldl","-lpthread","-lm","-o",tmp/"test"])
        run([tmp/"test"]+(["bench"] if args.bench else []))
if __name__=="__main__":
    main()
