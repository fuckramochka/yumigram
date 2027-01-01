#!/usr/bin/env python3
"""Fault-inject each allocation and JNI/decoder error in exact R2 entry body.

Synthetic JNI/Opus/bridge faults; test every ownership and publication exit in
isolation, rather than requiring OOM on an Android phone.
"""
import os
from pathlib import Path
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
SOURCE=(JNI/"audio.c").read_text()
START=SOURCE.index("static inline void set_bits")
END=SOURCE.index("JNIEXPORT void JNICALL Java_org_telegram_ui_Stories_recorder_FfmpegAudioWaveformLoader_init",START)
COMMON=r"""
#include <assert.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include <stdio.h>
#include <string.h>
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
typedef struct { unsigned calls; } OggOpusFile;
extern OggOpusFile* op_open_file(const char*,int*);
extern int64_t op_pcm_total(OggOpusFile*,int);
extern int op_read(OggOpusFile*,int16_t*,size_t,void*);
extern void op_free(OggOpusFile*);
extern void* checked_malloc(size_t);
extern void* checked_calloc(size_t,size_t);
extern void checked_free(void*);
#include "yumi-core/include/yumi_waveform.h"
"""
HARNESS=r"""
enum Fault { NONE, NULL_PATH, UTF_FAIL, OPEN_FAIL, ALLOC_1, ALLOC_2,
    ALLOC_3, READ_1, READ_2, NEW_ARRAY, ACC_1, ACC_2, PACK };
static enum Fault fault;
static unsigned allocations, live_count, jni_gets, jni_releases, opens, closes,
    reads, array_new, array_set, acc_calls, pack_calls;
static OggOpusFile file;
static ByteArray array_storage;
static void* live[3];
static int fail_alloc(void) {
    allocations++; return fault==ALLOC_1+allocations-1 && allocations<=3;
}
static void* owned(void* p) {
    if(!p)return p;
    assert(live_count<3);
    live[live_count++]=p;
    return p;
}
void* checked_malloc(size_t n){return fail_alloc()?NULL:owned(malloc(n));}
void* checked_calloc(size_t a,size_t b){return fail_alloc()?NULL:owned(calloc(a,b));}
void checked_free(void* p){
    if(!p)return;
    for(unsigned i=0;i<live_count;i++){
        if(live[i]==p){live[i]=live[--live_count];free(p);return;}
    }
    assert(!"double free or non-owned pointer");
}
OggOpusFile* op_open_file(const char* path,int* error){
    assert(path!=NULL); opens++;
    if(fault==OPEN_FAIL){*error=-1;return NULL;}
    file.calls=0;*error=0;return &file;
}
int64_t op_pcm_total(OggOpusFile* f,int link){assert(f==&file&&link==-1);return 100;}
int op_read(OggOpusFile* f,int16_t* dst,size_t cap,void* link){
    assert(f==&file&&dst&&cap>=50&&link==NULL); reads++;
    if((fault==READ_1&&reads==1)||(fault==READ_2&&reads==2))return -3;
    if(++f->calls==3)return 0;
    for(unsigned i=0;i<50;i++)dst[i]=(int16_t)(1000+i*300);
    return 50;
}
void op_free(OggOpusFile* f){assert(f==&file);closes++;}
static const char* get(JNIEnv* env,jstring path,int flags){
    assert(path!=NULL&&flags==0); jni_gets++;return fault==UTF_FAIL?NULL:path;
}
static void release(JNIEnv* env,jstring path,const char* bytes){assert(path==bytes);jni_releases++;}
static jbyteArray make_array(JNIEnv* env,size_t n){
    assert(n==63);array_new++;
    return fault==NEW_ARRAY?NULL:&array_storage;
}
static void set(JNIEnv* env,jbyteArray a,size_t offset,size_t n,const jbyte* bytes){
    assert(a==&array_storage&&offset==0&&n==63);array_set++;memcpy(a->data,bytes,n);
}
static const struct Interface ops={get,release,make_array,set};
static JNIEnv env=&ops;
#ifdef BRIDGE_AVAILABLE
uint32_t yumi_core_abi_version(void){return 1;}
int32_t yumi_core_waveform_accumulate_v1(YumiWaveformState* state,uint32_t stride,const int16_t* pcm,size_t count){
    assert(state&&stride==1&&pcm&&count==50);acc_calls++;
    if((fault==ACC_1&&acc_calls==1)||(fault==ACC_2&&acc_calls==2))return -1;
    return 0;
}
int32_t yumi_core_waveform_pack_v1(const YumiWaveformState* state,uint16_t peak,uint8_t* out){
    assert(state&&peak>=2500&&out);pack_calls++;
    if(fault==PACK)return -1;
    memset(out,0,63);return 0;
}
#endif
extern jbyteArray Java_org_telegram_messenger_MediaController_getWaveform(JNIEnv*,jclass,jstring);
static void reset(enum Fault what){
    assert(live_count==0); fault=what;
    allocations=jni_gets=jni_releases=opens=closes=reads=array_new=array_set=acc_calls=pack_calls=0;
}
int main(void){
#ifdef BRIDGE_AVAILABLE
    const int native=1;
#else
    const int native=0;
#endif
    unsigned cases=0;
    unsigned repetitions=32;
    for(unsigned rep=0;rep<repetitions;rep++){
        for(enum Fault f=NONE; f<=PACK; f++){
            if(native&&(f==ALLOC_2||f==ALLOC_3))continue;
            if(!native&&(f==ACC_1||f==ACC_2||f==PACK))continue;
            reset(f);
            jbyteArray out=Java_org_telegram_messenger_MediaController_getWaveform(&env,NULL,f==NULL_PATH?NULL:"fixture");
            assert(live_count==0);
            assert(jni_gets==(f!=NULL_PATH));
            assert(jni_releases==(f!=NULL_PATH&&f!=UTF_FAIL));
            assert(opens==jni_releases);
            assert(closes==(opens&&f!=OPEN_FAIL));
            assert(out==(f==NONE?&array_storage:NULL));
            assert(array_set==(f==NONE));
            assert(array_new==(f==NONE||f==NEW_ARRAY||(!native&&f==ALLOC_3)));
            assert(reads==(f==NONE||f==NEW_ARRAY||f==PACK||f==ALLOC_3?3:
                          f==READ_1||f==ACC_1?1:
                          f==READ_2||f==ACC_2?2:0));
            if(native){
                assert(acc_calls==(f==NONE||f==NEW_ARRAY||f==PACK||f==ACC_2?2:
                                  f==READ_2||f==ACC_1?1:0));
                assert(pack_calls==(f==NONE||f==NEW_ARRAY||f==PACK));
            }
            cases++;
        }
    }
    printf("PASS %u ownership/publication fault cases (native=%d), no leaked candidate allocations\n",cases,native);
}
"""
with tempfile.TemporaryDirectory(prefix="waveform-ownership-") as d:
    t=Path(d)
    (t/"candidate.c").write_text(COMMON+r"""
#define malloc checked_malloc
#define calloc checked_calloc
#define free checked_free
"""+SOURCE[START:END])
    (t/"main.c").write_text(COMMON+HARNESS)
    cc=os.environ.get("CC","cc")
    for mode in ("legacy","unavailable","native"):
        defs=[] if mode=="legacy" else ["-DYUMI_CORE_WAVEFORM_EXPERIMENT=1"]
        bridge=["-DBRIDGE_AVAILABLE"] if mode=="native" else []
        subprocess.run([cc,"-std=c11","-O2","-ffast-math","-fno-strict-aliasing","-I",str(JNI),
                        *defs,*bridge,str(t/"candidate.c"),str(t/"main.c"),"-o",str(t/"runner")],check=True)
        subprocess.run([str(t/"runner")],check=True)
