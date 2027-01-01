/* Optional QA-only render contour. No heap allocation, JNI array pins,
 * Android state, or persistent native handles in the frame path. */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include "../include/yumi_core_bridge.h"

_Static_assert(sizeof(jfloat)==sizeof(float), "JNI float width");
extern int32_t yumi_core_yumior_contour_batch_v1(
        const float*,const float*,const float*,const float*,float*,size_t) __attribute__((weak));

JNIEXPORT jboolean JNICALL Java_org_telegram_ui_Components_yumior_YumiorOrbitPhysics_batchNative(
        JNIEnv *env,jclass clazz,jfloatArray cos,jfloatArray sin,jfloatArray base,jfloatArray params,jfloatArray xy,jint count) {
    (void)clazz;
    if (count<=0 || count>65 || !cos || !sin || !base || !params || !xy
        || !yumi_core_abi_version || yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION || !yumi_core_yumior_contour_batch_v1
        || (*env)->GetArrayLength(env,cos)!=48 || (*env)->GetArrayLength(env,sin)!=48
        || (*env)->GetArrayLength(env,base)!=48 || (*env)->GetArrayLength(env,params)!=11*count
        || (*env)->GetArrayLength(env,xy)!=98*count) return JNI_FALSE;
    /* Bounded stack scratch (~29 KiB), output published only on success. */
    float c[48],s[48],b[48],p[65*11],out[65*98];
    (*env)->GetFloatArrayRegion(env,cos,0,48,c);
    if ((*env)->ExceptionCheck(env)) return JNI_FALSE;
    (*env)->GetFloatArrayRegion(env,sin,0,48,s);
    if ((*env)->ExceptionCheck(env)) return JNI_FALSE;
    (*env)->GetFloatArrayRegion(env,base,0,48,b);
    if ((*env)->ExceptionCheck(env)) return JNI_FALSE;
    (*env)->GetFloatArrayRegion(env,params,0,count*11,p);
    if ((*env)->ExceptionCheck(env)) return JNI_FALSE;
    int32_t ok=yumi_core_yumior_contour_batch_v1(c,s,b,p,out,(size_t)count);
    if (ok==1) (*env)->SetFloatArrayRegion(env,xy,0,98*count,out);
    return ok==1 && !(*env)->ExceptionCheck(env) ? JNI_TRUE : JNI_FALSE;
}
