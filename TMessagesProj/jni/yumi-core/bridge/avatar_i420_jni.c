#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include "../include/yumi_core_bridge.h"
_Static_assert(sizeof(jint) == sizeof(uint32_t), "ARGB pixel width");
extern int32_t yumi_core_avatar_i420_v1(const uint32_t*,size_t,size_t,uint8_t*,size_t,uint8_t*,size_t,uint8_t*,size_t,size_t,size_t,size_t) __attribute__((weak));

typedef struct Plane {uint8_t*ptr;size_t len;} Plane;
static int plane(JNIEnv*env,jobject buffer,int width,int height,int stride,jmethodID readonly,jmethodID limit,Plane*out){
    if(!buffer||width<=0||height<=0||stride<width||stride>16384)return 0;
    size_t need=(size_t)stride*(height-1)+(size_t)width;
    jboolean ro=(*env)->CallBooleanMethod(env,buffer,readonly);
    if((*env)->ExceptionCheck(env)||ro)return 0;
    jint lim=(*env)->CallIntMethod(env,buffer,limit);
    if((*env)->ExceptionCheck(env)||lim<0||(size_t)lim<need)return 0;
    jlong capacity=(*env)->GetDirectBufferCapacity(env,buffer);
    void *ptr=(*env)->GetDirectBufferAddress(env,buffer);
    if(!ptr||capacity<0||(uint64_t)capacity<need||(uintptr_t)ptr>UINTPTR_MAX-need)return 0;
    out->ptr=ptr;out->len=need;return 1;
}
static int overlap(Plane a,Plane b){
    uintptr_t pa=(uintptr_t)a.ptr,pb=(uintptr_t)b.ptr;
    return pa<pb+b.len&&pb<pa+a.len;
}

JNIEXPORT jboolean JNICALL Java_org_telegram_ui_Components_voip_AvatarI420Kernel_nativeConvert(
        JNIEnv*env,jclass clazz,jintArray argb,jint w,jint h,jobject y,jobject u,jobject v,jint sy,jint su,jint sv){
    (void)clazz;
    if(!argb||w<=0||h<=0||w>1024||h>1024||(*env)->GetArrayLength(env,argb)!=w*h
        ||!yumi_core_abi_version||yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION||!yumi_core_avatar_i420_v1)return JNI_FALSE;
    jclass bufferClass=(*env)->FindClass(env,"java/nio/ByteBuffer");
    if(!bufferClass)return JNI_FALSE;
    jmethodID ro=(*env)->GetMethodID(env,bufferClass,"isReadOnly","()Z");
    if(!ro)return JNI_FALSE;
    jmethodID limit=(*env)->GetMethodID(env,bufferClass,"limit","()I");
    if(!limit)return JNI_FALSE;
    Plane py,pu,pv;
    int cw=(w+1)/2,ch=(h+1)/2;
    if(!plane(env,y,w,h,sy,ro,limit,&py)||!plane(env,u,cw,ch,su,ro,limit,&pu)||!plane(env,v,cw,ch,sv,ro,limit,&pv)
        ||overlap(py,pu)||overlap(py,pv)||overlap(pu,pv))return JNI_FALSE;
    jint *input=malloc(sizeof(jint)*(size_t)w*(size_t)h);
    if(!input)return JNI_FALSE;
    (*env)->GetIntArrayRegion(env,argb,0,w*h,input);
    if((*env)->ExceptionCheck(env)){free(input);return JNI_FALSE;}
    int ok=yumi_core_avatar_i420_v1((const uint32_t*)input,w,h,py.ptr,py.len,pu.ptr,pu.len,pv.ptr,pv.len,sy,su,sv);
    free(input);return ok==1?JNI_TRUE:JNI_FALSE;
}
