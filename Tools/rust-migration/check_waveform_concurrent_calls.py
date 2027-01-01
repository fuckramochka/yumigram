#!/usr/bin/env python3
"""Exercise exact production C JNI waveform body with deterministically interleaved decoders.

Tests the prior shared-buffer overwrite without unsynchronized C reads/writes:
A reads PCM, B reads and finishes, then A consumes PCM. Real threads and barriers
force that specific ordering. Synthetic JNI/Opus, not an Android device or decoder.
"""
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
R1 = "f04ace45b68add2621f5ff475fdb7a090ba56f4c"
SRC = "TMessagesProj/jni/audio.c"
SYMBOL = "Java_org_telegram_messenger_MediaController_getWaveform"

def exact_body(src, name):
    start = src.index("static inline void set_bits")
    end = src.index("JNIEXPORT void JNICALL Java_org_telegram_ui_Stories_recorder_FfmpegAudioWaveformLoader_init", start)
    return src[start:end].replace(SYMBOL, name)

COMMON = r'''
#define _POSIX_C_SOURCE 200809L
#include <assert.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>
#include <stdio.h>
#include <pthread.h>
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
typedef const struct Interface* JNIEnv;
struct Interface {
  const char* (*GetStringUTFChars)(JNIEnv*,jstring,int);
  void (*ReleaseStringUTFChars)(JNIEnv*,jstring,const char*);
  jbyteArray (*NewByteArray)(JNIEnv*,size_t);
  void (*SetByteArrayRegion)(JNIEnv*,jbyteArray,size_t,size_t,const jbyte*);
};
typedef struct { char which; int consumed; } OggOpusFile;
extern OggOpusFile* op_open_file(const char*,int*);
extern int64_t op_pcm_total(OggOpusFile*,int);
extern int op_read(OggOpusFile*,int16_t*,size_t,void*);
extern void op_free(OggOpusFile*);
'''
HARNESS = r'''
static int overlap;
static pthread_barrier_t pcm_a_ready, b_finished;
OggOpusFile* op_open_file(const char* p,int* error) {
    OggOpusFile* f=calloc(1,sizeof(*f)); assert(f); f->which=p[0];*error=0;return f;
}
int64_t op_pcm_total(OggOpusFile* f,int link){(void)f;(void)link;return 100;}
static void wait(pthread_barrier_t* barrier) {
    int r=pthread_barrier_wait(barrier); assert(r==0 || r==PTHREAD_BARRIER_SERIAL_THREAD);
}
int op_read(OggOpusFile* f,int16_t* b,size_t n,void* x){
    (void)x;assert(n>=100);
    if(f->consumed++)return 0;
    if (overlap && f->which=='B') wait(&pcm_a_ready);
    for(int i=0;i<100;i++)b[i]=f->which=='A'?0:(int16_t)(1000+i*300);
    // A's decoded bytes are valid, then B deliberately overwrites any shared
    // buffer before A's getWaveform call begins aggregating them.
    if (overlap && f->which=='A') {wait(&pcm_a_ready);wait(&b_finished);}
    return 100;
}
void op_free(OggOpusFile* f){free(f);}
static const char* get(JNIEnv* e,jstring p,int f){(void)e;(void)f;return p;}
static void release(JNIEnv* e,jstring p,const char* q){(void)e;assert(p==q);}
static jbyteArray new_array(JNIEnv* e,size_t n){(void)e;assert(n==63);return calloc(1,sizeof(ByteArray));}
static void set(JNIEnv* e,jbyteArray a,size_t start,size_t n,const jbyte* p){(void)e;assert(start==0&&n==63);memcpy(a->data,p,n);}
static const struct Interface iface={get,release,new_array,set};
static JNIEnv env=&iface;
extern jbyteArray r1_waveform(JNIEnv*,jclass,jstring);
extern jbyteArray r2_waveform(JNIEnv*,jclass,jstring);
#ifdef NEW_ARCHIVE
uint32_t yumi_core_abi_version(void){return 1;}
#endif
typedef jbyteArray (*Waveform)(JNIEnv*,jclass,jstring);
typedef struct {Waveform fn;const char* name;jbyteArray out;} Request;
static void* call(void* ptr){
    Request* r=ptr;r->out=r->fn(&env,NULL,r->name);
    if(r->name[0]=='B')wait(&b_finished);
    return NULL;
}
static unsigned verify(Waveform fn,unsigned trials){
    jbyteArray a=fn(&env,NULL,"A"), b=fn(&env,NULL,"B");
    assert(a&&b&&memcmp(a->data,b->data,63)!=0);
    unsigned corrupt=0;
    for(unsigned i=0;i<trials;i++){
        assert(!pthread_barrier_init(&pcm_a_ready,NULL,2));
        assert(!pthread_barrier_init(&b_finished,NULL,2));
        Request ra={fn,"A",NULL},rb={fn,"B",NULL};pthread_t ta,tb;
        overlap=1;
        assert(!pthread_create(&ta,NULL,call,&ra));assert(!pthread_create(&tb,NULL,call,&rb));
        assert(!pthread_join(ta,NULL));assert(!pthread_join(tb,NULL));overlap=0;
        assert(ra.out&&rb.out);assert(!memcmp(rb.out->data,b->data,63));
        if(memcmp(ra.out->data,a->data,63)!=0)corrupt++;
        free(ra.out);free(rb.out);
        assert(!pthread_barrier_destroy(&pcm_a_ready));assert(!pthread_barrier_destroy(&b_finished));
    }
    free(a);free(b);return corrupt;
}
int main(void){
    const unsigned trials=200;
    const unsigned old=verify(r1_waveform,trials), now=verify(r2_waveform,trials);
    assert(old==trials);assert(now==0);
    assert(!r2_waveform(&env,NULL,NULL));
    printf("PASS R1 corrupted %u/%u forced overlaps; R2 corrupted %u/%u\n",old,trials,now,trials);
}
'''

def run(args):
    subprocess.run([str(x) for x in args],check=True)

with tempfile.TemporaryDirectory(prefix="yumi-waveform-owners-") as tmp:
    temp=Path(tmp)
    r1=subprocess.check_output(["git","show",f"{R1}:{SRC}"],cwd=ROOT,text=True)
    r2=(ROOT/SRC).read_text()
    for src,name in ((r1,"r1_waveform"),(r2,"r2_waveform")):
        (temp/(name+".c")).write_text(COMMON+'\n#include "yumi-core/include/yumi_waveform.h"\n'+exact_body(src,name))
    (temp/"main.c").write_text(COMMON+HARNESS)
    cc=os.environ.get("CC","cc")
    rustc=os.environ.get("RUSTC","rustc")
    flags=["-O2","-std=c11","-pthread","-ffast-math","-fno-strict-aliasing","-I",ROOT/"TMessagesProj/jni"]
    run([cc,*flags,"-c",temp/"r1_waveform.c","-o",temp/"r1.o"])
    run([rustc,"--edition=2024","--crate-type=staticlib","-C","opt-level=3","--crate-name","owner_waveform",ROOT/"TMessagesProj/jni/yumi-core/src/waveform.rs","-o",temp/"waveform.a"])
    for mode in ("legacy","missing","native"):
        experiment=[] if mode=="legacy" else ["-DYUMI_CORE_WAVEFORM_EXPERIMENT=1"]
        direct=["-DNEW_ARCHIVE"] if mode=="native" else []
        lib=["-Wl,--whole-archive",temp/"waveform.a","-Wl,--no-whole-archive","-ldl","-lm"] if mode=="native" else []
        run([cc,*flags,*experiment,"-c",temp/"r2_waveform.c","-o",temp/"r2.o"])
        run([cc,*flags,*direct,temp/"main.c",temp/"r1.o",temp/"r2.o",*lib,"-o",temp/"test"])
        print(mode,flush=True);run([temp/"test"])
