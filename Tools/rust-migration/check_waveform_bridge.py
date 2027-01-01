#!/usr/bin/env python3
"""Differential test using exact baseline/current JNI waveform function bodies.

Decoded PCM and JNI are synthetic stubs. No claim of Opus decoder, Android
linkage/device, or end-to-end speed. Rust archive is deliberately forced into
the test executable for the new-archive mode (production prelinks tgrust.o).
"""
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
BASE = "95edd4fe34b30ccc1e70583fba4dc9f607b48f76"
JNI = ROOT / "TMessagesProj" / "jni"
REL_AUDIO = "TMessagesProj/jni/audio.c"
BASELINE = subprocess.check_output(["git", "show", f"{BASE}:{REL_AUDIO}"], cwd=ROOT, text=True)
CANDIDATE = (JNI / "audio.c").read_text()


def extract(source):
    start = source.index("static inline void set_bits")
    end = source.index("JNIEXPORT void JNICALL Java_org_telegram_ui_Stories_recorder_FfmpegAudioWaveformLoader_init", start)
    return source[start:end]


COMMON = r'''
#include <assert.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>
#include <stdio.h>
#define OPUS_OK 0
#define JNIEXPORT
#define LOGE(...) ((void)0)
#define MAX(a,b) ((a)>(b)?(a):(b))
#define MIN(a,b) ((a)<(b)?(a):(b))
typedef unsigned char jbyte;
typedef const char* jstring;
typedef void* jclass;
typedef struct { unsigned char data[63]; } ByteArray;
typedef ByteArray* jbyteArray;
typedef struct Interface* JNIEnv;
struct Interface {
  const char* (*GetStringUTFChars)(JNIEnv*, jstring, int);
  void (*ReleaseStringUTFChars)(JNIEnv*,jstring,const char*);
  jbyteArray (*NewByteArray)(JNIEnv*,size_t);
  void (*SetByteArrayRegion)(JNIEnv*,jbyteArray,size_t,size_t,const jbyte*);
};
extern void* test_malloc(size_t);
extern void* test_calloc(size_t,size_t);
#define malloc test_malloc
#define calloc test_calloc
typedef struct { size_t offset; unsigned calls; } OggOpusFile;
extern OggOpusFile* op_open_file(const char*, int*);
extern int64_t op_pcm_total(OggOpusFile*,int);
extern int op_read(OggOpusFile*,int16_t*,size_t,void*);
extern void op_free(OggOpusFile*);
'''
HARNESS = r'''
#include "yumi-core/include/yumi_waveform.h"
#undef malloc
#undef calloc
#include <limits.h>
static int16_t pcm[150000];
static size_t length, chunk;
static int64_t total;
static int openFail, decodeFail, javaFail, allocFail;
static unsigned regionCalls, allocCalls, testVersion=1;
static OggOpusFile file;
static uint32_t randomState=0x31415926u;
static uint32_t next(void) {randomState ^= randomState<<13;randomState ^= randomState>>17;randomState ^= randomState<<5;return randomState;}
void* test_malloc(size_t n) {allocCalls++;return allocFail ? NULL : malloc(n);}
void* test_calloc(size_t a,size_t b) {allocCalls++;return allocFail ? NULL : calloc(a,b);}
OggOpusFile* op_open_file(const char* p, int* e){*e=openFail?-1:0;memset(&file,0,sizeof(file));return openFail?NULL:&file;}
int64_t op_pcm_total(OggOpusFile* f,int a){return total;}
int op_read(OggOpusFile* f,int16_t* b,size_t n,void* t){
    if (decodeFail && f->calls++==1) return -3;
    size_t left=length-f->offset;
    size_t k=left<chunk?left:chunk;
    k=k<n?k:n;
    memcpy(b,pcm+f->offset,k*sizeof(*b)); f->offset+=k;
    return (int)k;
}
void op_free(OggOpusFile* f){assert(f==&file);}
static const char* get(JNIEnv* e,jstring p,int f){return p;}
static void release(JNIEnv* e,jstring p,const char* q){assert(p==q);}
static jbyteArray new_array(JNIEnv* e,size_t n){assert(n==63);return javaFail?NULL:calloc(1,sizeof(ByteArray));}
static void set(JNIEnv* e,jbyteArray a,size_t start,size_t n,const jbyte* p){assert(start==0&&n==63);regionCalls++;memcpy(a->data,p,n);}
static struct Interface iface={get,release,new_array,set};
static JNIEnv env=&iface;
extern jbyteArray baseline_waveform(JNIEnv*,jclass,jstring);
extern jbyteArray candidate_waveform(JNIEnv*,jclass,jstring);
extern int16_t* baseline_buffer;
extern int16_t* candidate_buffer;
#ifdef TEST_NEW_ARCHIVE
// The archive's real waveform exports are linked with whole-archive on the host.
// The version endpoint is stubbed to exercise version incompatibility.
uint32_t yumi_core_abi_version(void) { return testVersion; }
#endif
static unsigned tested;
static void compare(int expectRust) {
    // With EXPT off/missing version, candidate uses legacy static buffer. Reset
    // both here so simulated allocation errors remain comparable.
    free(baseline_buffer); baseline_buffer=NULL;
    free(candidate_buffer); candidate_buffer=NULL;
    regionCalls=allocCalls=0;
    jbyteArray a=baseline_waveform(&env,NULL,"fixture");
    unsigned oldRegions=regionCalls;
    regionCalls=allocCalls=0;
    jbyteArray b=candidate_waveform(&env,NULL,"fixture");
    assert((a==NULL)==(b==NULL));
    assert(oldRegions==regionCalls);
    if(a) assert(memcmp(a,b,63)==0);
    if(!openFail && !allocFail && expectRust) {
        assert(candidate_buffer==NULL); // experimental branch owns temporary PCM
        assert(allocCalls==1);
    }
    if(!openFail && !allocFail && !expectRust) assert(candidate_buffer!=NULL);
    free(a);free(b);tested++;
}
int main(void) {
#ifdef TEST_NEW_ARCHIVE
    const int fresh=1;
#else
    const int fresh=0;
#endif
    assert(sizeof(YumiWaveformState)==216);
    assert(offsetof(YumiWaveformState,peaks)==14);
    const size_t lens[]={0,1,2,3,99,100,101,199,200,201,4095,4096,4097,65535,65536,65537,150000};
    const int64_t totals[]={-1,0,1,99,100,101,199,200,201,250,10000,150000,214748364800LL,429496729900LL};
    const size_t chunks[]={1,3,97,257,4096,65536};
    for(unsigned i=0;i<sizeof(lens)/sizeof(lens[0]);i++) {
      length=lens[i];
      for(size_t j=0;j<length;j++) pcm[j]=(j%11==0)?INT16_MIN:(j%17==0?0:(int16_t)next());
      for(unsigned t=0;t<sizeof(totals)/sizeof(totals[0]);t++) {
        total=totals[t];
        for(unsigned c=0;c<sizeof(chunks)/sizeof(chunks[0]);c++) {chunk=chunks[c]; compare(fresh);}
      }
    }
    for(unsigned i=0;i<300;i++){
        length=next()%150000; total=next()%300000;chunk=1+next()%65536;
        for(size_t j=0;j<length;j++) pcm[j]=(int16_t)next();
        compare(fresh);
    }
    // Silent, constant and signed-edge full-scale vectors; exact byte compare.
    length=10000; total=10000;chunk=137;
    for(unsigned mode=0;mode<4;mode++){
      for(size_t j=0;j<length;j++)pcm[j]=mode==0?0:mode==1?1:mode==2?INT16_MIN:INT16_MAX;
      compare(fresh);
    }
    length=100; total=100; chunk=7;
    for(int64_t sum=158000;sum<3276800;sum+=500) {
      int64_t left=sum;
      for(size_t j=0;j<length;j++) {
        int64_t k=left>32767?32767:left;
        pcm[j]=(int16_t)k; left-=k;
      }
      compare(fresh);
    }
    openFail=1;compare(fresh);openFail=0;
    decodeFail=1;compare(fresh);decodeFail=0;
    javaFail=1;compare(fresh);javaFail=0;
    allocFail=1;compare(fresh);allocFail=0;
#ifdef TEST_NEW_ARCHIVE
    // Version mismatch selects original C implementation before reading PCM.
    testVersion=2;compare(0);testVersion=1;
    // Invalid arguments or state must not mutate state or output.
    YumiWaveformState state={0}, zero={0};
    uint8_t out[63]; memset(out, 0xAB, sizeof(out));
    assert(yumi_core_waveform_accumulate_v1(&state,0,pcm,1)==-1);
    assert(yumi_core_waveform_accumulate_v1(&state,1,NULL,1)==-1);
    assert(yumi_core_waveform_accumulate_v1(&state,1,pcm,65537)==-1);
    assert(memcmp(&state,&zero,sizeof(state))==0);
    state.bucket=101;
    assert(yumi_core_waveform_pack_v1(&state,2500,out)==-1);
    for(unsigned i=0;i<sizeof(out);i++)assert(out[i]==0xAB);
    assert(yumi_core_waveform_accumulate_v1(NULL,1,pcm,1)==-1);
    assert(yumi_core_waveform_pack_v1(NULL,2500,out)==-1);
    assert(yumi_core_waveform_pack_v1(&zero,2500,NULL)==-1);
    // Verify C unsigned-index wrap semantics on impossible real-file size.
    state=zero;state.sample_index=UINT64_MAX-1; int16_t x[]={1,2,3,4};
    assert(yumi_core_waveform_accumulate_v1(&state,5,x,4)==0);
    assert(state.sample_index==2 && state.bucket==2 &&
           state.peaks[0]==2 && state.peaks[1]==3 && state.peak==4);
#endif
    free(baseline_buffer);free(candidate_buffer);
    printf("PASS %u exact baseline/current JNI waveform fixture calls (synthetic PCM/JNI; Rust=%d)\n",tested,fresh);
}
'''


def run(args):
    subprocess.run([str(a) for a in args], check=True)


with tempfile.TemporaryDirectory(prefix="yumior-waveform-") as tmp:
    td = Path(tmp)
    cc = os.environ.get("CC", "cc")
    rustc = os.environ.get("RUSTC", "rustc")
    for name, source in (("baseline", BASELINE), ("candidate", CANDIDATE)):
        body = extract(source)
        body = body.replace("Java_org_telegram_messenger_MediaController_getWaveform", f"{name}_waveform")
        body = body.replace("sampleBuffer", f"{name}_buffer")
        (td / f"{name}.c").write_text(COMMON + "\n#include \"yumi-core/include/yumi_waveform.h\"\n" + body)
    (td / "harness.c").write_text(COMMON + HARNESS)
    flags = ["-std=c11", "-O2", "-ffast-math", "-funroll-loops", "-fno-strict-aliasing", "-fno-math-errno", "-I", JNI]
    run([cc, *flags, "-c", td/"baseline.c", "-o", td/"baseline.o"])
    run([rustc, "--edition=2024", "--crate-type=staticlib", "-C", "opt-level=3",
         "--crate-name", "waveform_test", JNI/"yumi-core/src/waveform.rs", "-o", td/"libwaveform.a"])
    for mode in ("default", "old", "new"):
        experiment = [] if mode == "default" else ["-DYUMI_CORE_WAVEFORM_EXPERIMENT=1"]
        run([cc, *flags, *experiment, "-c", td/"candidate.c", "-o", td/"candidate.o"])
        testdef = ["-DTEST_NEW_ARCHIVE"] if mode == "new" else []
        libs = ["-Wl,--whole-archive", td/"libwaveform.a", "-Wl,--no-whole-archive", "-ldl", "-lpthread", "-lm"] if mode == "new" else []
        run([cc, *flags, *testdef, td/"harness.c", td/"baseline.o", td/"candidate.o", *libs, "-o", td/mode])
        run([td/mode])
