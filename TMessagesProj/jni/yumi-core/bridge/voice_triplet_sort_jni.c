/* Optional local particle ordering; no text, audio, Android objects or persistent state. */
#include <jni.h>
#include <stdlib.h>
#include <stddef.h>
#include <stdint.h>
#include "../include/yumi_core_bridge.h"

_Static_assert(sizeof(jfloat)==sizeof(float), "JNI float width");
extern int32_t yumi_core_voice_triplet_sort_v1(float*,size_t) __attribute__((weak));
JNIEXPORT jboolean JNICALL Java_org_telegram_ui_VoiceLive_VoiceDustTripletSort_nativeSort(
        JNIEnv*env,jclass clazz,jfloatArray data,jint count){
    (void)clazz;
    if(!data||count<0||count>4096||(*env)->GetArrayLength(env,data)<count*3
        ||!yumi_core_abi_version||yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION
        ||!yumi_core_voice_triplet_sort_v1)return JNI_FALSE;
    if(count<2)return JNI_TRUE;
    float *copy=malloc(sizeof(float)*3u*(size_t)count);
    if(!copy)return JNI_FALSE;
    (*env)->GetFloatArrayRegion(env,data,0,3*count,copy);
    if((*env)->ExceptionCheck(env)){free(copy);return JNI_FALSE;}
    int ok=yumi_core_voice_triplet_sort_v1(copy,(size_t)count);
    if(ok==1)(*env)->SetFloatArrayRegion(env,data,0,3*count,copy);
    free(copy);return ok==1&&!(*env)->ExceptionCheck(env)?JNI_TRUE:JNI_FALSE;
}
