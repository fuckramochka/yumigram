#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stddef.h>
extern int32_t dust_histogram(const uint32_t*,size_t,size_t,size_t,int32_t*);
JNIEXPORT jint JNICALL Java_org_telegram_ui_Components_DustProof_nativeHistogram(
        JNIEnv*env,jclass clazz,jintArray pixels,jint w,jint h,jint step,jintArray edges){
    (void)clazz;
    if(!pixels||!edges||w<=0||w>1024||h<=0||h>1024||step<=0||step>1024
        ||(*env)->GetArrayLength(env,pixels)!=w*h||(*env)->GetArrayLength(env,edges)!=8)return -1;
    jint *input=malloc(sizeof(jint)*(size_t)w*(size_t)h),result[8]={0};
    if(!input)return -1;
    (*env)->GetIntArrayRegion(env,pixels,0,w*h,input);
    if((*env)->ExceptionCheck(env)){free(input);return -1;}
    int32_t count=dust_histogram((const uint32_t*)input,(size_t)w,(size_t)h,(size_t)step,(int32_t*)result);
    free(input);
    if(count>0)(*env)->SetIntArrayRegion(env,edges,0,8,result);
    return count;
}
