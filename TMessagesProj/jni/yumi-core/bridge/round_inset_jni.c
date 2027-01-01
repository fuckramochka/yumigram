/* Optional render-only inward offset geometry. No media frames or renderer
 * state cross this boundary. Bounded stack arrays, no retained JNI pins. */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include "../include/yumi_core_bridge.h"

_Static_assert(sizeof(jfloat)==sizeof(float), "JNI geometry float width");
extern int32_t yumi_core_round_inset_project_v1(
    const float*,const float*,const float*,float,float,float,float*) __attribute__((weak));
JNIEXPORT jboolean JNICALL Java_org_telegram_utils_roundvideo_RoundVideoInsetKernel_nativeProject(
        JNIEnv* env,jclass clazz,jfloatArray edge,jfloatArray scratch,jfloatArray rays,jfloat cx,jfloat cy,jfloat inset,jfloatArray out){
    (void)clazz;
    if(!edge||!scratch||!rays||!out||!yumi_core_abi_version||yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION
        ||!yumi_core_round_inset_project_v1||(*env)->GetArrayLength(env,edge)!=1024
        ||(*env)->GetArrayLength(env,scratch)!=1024||(*env)->GetArrayLength(env,rays)!=1536||(*env)->GetArrayLength(env,out)!=1024)return JNI_FALSE;
    float a[1024],b[1024],r[1536],result[1024];
    (*env)->GetFloatArrayRegion(env,edge,0,1024,a);
    if((*env)->ExceptionCheck(env))return JNI_FALSE;
    (*env)->GetFloatArrayRegion(env,scratch,0,1024,b);
    if((*env)->ExceptionCheck(env))return JNI_FALSE;
    (*env)->GetFloatArrayRegion(env,rays,0,1536,r);
    if((*env)->ExceptionCheck(env))return JNI_FALSE;
    int32_t ok=yumi_core_round_inset_project_v1(a,b,r,cx,cy,inset,result);
    if(ok==1)(*env)->SetFloatArrayRegion(env,out,0,1024,result);
    return ok==1&&!(*env)->ExceptionCheck(env)?JNI_TRUE:JNI_FALSE;
}
