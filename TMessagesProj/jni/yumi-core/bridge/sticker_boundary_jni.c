/* Optional pure downscaled mask scan; no Bitmap or segmentation model handle.
 * Owner-local bounded input copy, no critical/persistent JNI pin. */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stddef.h>
#include "../include/yumi_core_bridge.h"

_Static_assert(sizeof(jint)==sizeof(int32_t), "JNI ARGB pixel width");
extern int32_t yumi_core_sticker_boundary_v1(const int32_t*,size_t,size_t,int32_t*) __attribute__((weak));
JNIEXPORT jboolean JNICALL Java_org_telegram_ui_Components_Paint_Views_StickerMaskBoundary_nativeScan(
        JNIEnv*env,jclass clazz,jintArray pixels,jint w,jint h,jintArray out){
    (void)clazz;
    if(!pixels||!out||w<2||w>512||h<2||h>512||!yumi_core_abi_version
        ||yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION||!yumi_core_sticker_boundary_v1
        ||(*env)->GetArrayLength(env,pixels)!=w*h||(*env)->GetArrayLength(env,out)!=2*(w+h))return JNI_FALSE;
    jint *input=malloc(sizeof(jint)*(size_t)w*(size_t)h), result[2048];
    if(!input)return JNI_FALSE;
    (*env)->GetIntArrayRegion(env,pixels,0,w*h,input);
    if((*env)->ExceptionCheck(env)){free(input);return JNI_FALSE;}
    int32_t ok=yumi_core_sticker_boundary_v1((const int32_t*)input,(size_t)w,(size_t)h,(int32_t*)result);
    free(input);
    if(ok==1)(*env)->SetIntArrayRegion(env,out,0,2*(w+h),result);
    return ok==1&&!(*env)->ExceptionCheck(env)?JNI_TRUE:JNI_FALSE;
}
