/* Optional exact 16 kHz caption PCM preparation, not recognition/decoder. */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>
#include "../include/yumi_core_bridge.h"
#include "../include/caption_pcm_bridge.h"

_Static_assert(sizeof(jshort)==sizeof(int16_t) && sizeof(jfloat)==sizeof(float), "caption PCM JNI width");
_Static_assert(sizeof(jdouble)==sizeof(double) && sizeof(double)==sizeof(uint64_t), "caption phase JNI width");

static int caption_available(void) {
    return yumi_core_abi_version && yumi_core_abi_version()==YUMI_CORE_ABI_VERSION && yumi_core_caption_pcm_v1;
}
JNIEXPORT jboolean JNICALL Java_org_telegram_ui_Stories_recorder_CaptionPcmNative_nativeAvailable(JNIEnv* env,jclass clazz) {
    (void)env;(void)clazz;return caption_available()?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT jint JNICALL Java_org_telegram_ui_Stories_recorder_CaptionPcmNative_nativeConvert(JNIEnv* env,jclass clazz,
        jobject input,jint input_len,jboolean swap,jint rate,jint ch,jdouble pos,jfloatArray output,jint out_off,jint out_room,
        jfloatArray pending,jint pending_off,jdoubleArray out_pos,jint budget) {
    (void)clazz;
    if(!caption_available()||!input||!output||!pending||!out_pos||input_len<0||(size_t)input_len>YUMI_CORE_CAPTION_PCM_INPUT_MAX
        ||out_off<0||out_room<0||pending_off<0||rate<=0||ch<=0||budget<=0||(size_t)budget>YUMI_CORE_CAPTION_PCM_OUTPUT_MAX
        ||(*env)->IsSameObject(env,output,pending))return -1;
    const jsize out_len=(*env)->GetArrayLength(env,output),pending_len=(*env)->GetArrayLength(env,pending);
    if((jlong)out_off+out_room>out_len||pending_off>pending_len||(*env)->GetArrayLength(env,out_pos)!=1
        ||(jlong)out_room+pending_len-pending_off<budget)return -1;
    const jlong cap=(*env)->GetDirectBufferCapacity(env,input);void* address=(*env)->GetDirectBufferAddress(env,input);
    if(cap<input_len||!address||((uintptr_t)address&1))return -1;
    float local[2048];float* scratch=budget<=2048?local:(float*)malloc((size_t)budget*sizeof(float));
    if(!scratch)return -1;
    double new_pos=0;
    int32_t written=yumi_core_caption_pcm_v1((const int16_t*)address,(size_t)input_len,swap?1:0,(uint32_t)rate,(uint32_t)ch,pos,
        scratch,(size_t)budget,&new_pos);
    uint64_t pos_bits;memcpy(&pos_bits,&new_pos,sizeof(pos_bits));
    // Bitwise finite check remains effective under the app C fast-math flags.
    if(written<0||written>budget||(pos_bits&UINT64_C(0x7ff0000000000000))==UINT64_C(0x7ff0000000000000)
        ||new_pos<0.0||new_pos>128.0)goto invalid;
    const int32_t take=written<out_room?written:out_room,left=written-take;
    if(left>pending_len-pending_off)goto invalid;
    // All lengths and offsets checked before publication. No pinned Java array.
    if(take)(*env)->SetFloatArrayRegion(env,output,out_off,take,scratch);
    if((*env)->ExceptionCheck(env))goto invalid;
    if(left)(*env)->SetFloatArrayRegion(env,pending,pending_off,left,scratch+take);
    if((*env)->ExceptionCheck(env))goto invalid;
    (*env)->SetDoubleArrayRegion(env,out_pos,0,1,&new_pos);
    if((*env)->ExceptionCheck(env))goto invalid;
    if(scratch!=local)free(scratch);
    return written;
invalid:
    if(scratch!=local)free(scratch);
    return -1;
}
