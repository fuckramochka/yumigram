#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include "../include/yumi_core_bridge.h"
#include "../include/yumi_style_runs_bridge.h"

_Static_assert(sizeof(jint)==sizeof(int32_t),"JNI int width");
JNIEXPORT jintArray JNICALL Java_org_telegram_messenger_TextStyleRustBridge_projectNative(JNIEnv *env,jclass cls,jintArray rows){
    (void)cls;
    if(!rows || !yumi_core_abi_version || yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION || !yumi_core_style_runs_v1)return NULL;
    jsize len=(*env)->GetArrayLength(env,rows);
    if(len<0 || len%4!=0 || (size_t)len/4u>YUMI_STYLE_MAX_ENTITIES)return NULL;
    jint *out=malloc(YUMI_STYLE_OUT_ITEMS*sizeof(*out));
    if(!out)return NULL;
    jint *data=NULL;
    jintArray result=NULL;
    if(len && !(data=(*env)->GetIntArrayElements(env,rows,NULL)))goto cleanup;
    ptrdiff_t written=yumi_core_style_runs_v1((const int32_t*)data,(size_t)len/4u,(int32_t*)out,YUMI_STYLE_OUT_ITEMS);
    if(written>=2 && (size_t)written<=YUMI_STYLE_OUT_ITEMS && (written-2)%4==0){
        result=(*env)->NewIntArray(env,(jsize)written);
        if(result)(*env)->SetIntArrayRegion(env,result,0,(jsize)written,out);
        if((*env)->ExceptionCheck(env))result=NULL;
    }
cleanup:
    if(data)(*env)->ReleaseIntArrayElements(env,rows,data,JNI_ABORT);
    free(out);
    return result;
}
