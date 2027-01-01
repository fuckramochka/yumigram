#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include "../include/yumi_core_bridge.h"
#include "../include/yumi_dialog_sort_bridge.h"
_Static_assert(sizeof(jlong)==sizeof(int64_t),"JNI long width");
_Static_assert(sizeof(jint)==sizeof(int32_t),"JNI int width");
JNIEXPORT jintArray JNICALL Java_org_telegram_messenger_DialogSortRustBridge_projectNative(JNIEnv *env,jclass cls,jlongArray keys,jboolean filter){
    (void)cls;
    if(!keys||!yumi_core_abi_version||yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION||!yumi_core_dialog_sort_v1)return NULL;
    jsize len=(*env)->GetArrayLength(env,keys);
    if(len<0||len%2!=0||(size_t)len/2u>YUMI_DIALOG_SORT_MAX_ROWS)return NULL;
    size_t n=(size_t)len/2u;
    jint* out=n?malloc(n*sizeof(*out)):NULL;
    if(n&&!out)return NULL;
    jlong* in=NULL;
    jintArray result=NULL;
    if(len&&!(in=(*env)->GetLongArrayElements(env,keys,NULL)))goto cleanup;
    ptrdiff_t written=yumi_core_dialog_sort_v1((const int64_t*)in,n,(int32_t)(filter!=0),(int32_t*)out,n);
    if(written>=0&&(size_t)written==n){
        result=(*env)->NewIntArray(env,(jsize)n);
        if(result&&n)(*env)->SetIntArrayRegion(env,result,0,(jsize)n,out);
        if((*env)->ExceptionCheck(env))result=NULL;
    }
cleanup:
    if(in)(*env)->ReleaseLongArrayElements(env,keys,in,JNI_ABORT);
    free(out);return result;
}
