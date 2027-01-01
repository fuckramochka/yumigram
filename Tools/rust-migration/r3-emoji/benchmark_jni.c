// Host-only JNI adapter to measure marshalling + decode, not a release ABI.
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <limits.h>
extern int32_t *r3_emoji_benchmark_parse(const uint16_t *,size_t,int32_t,size_t *);
extern void r3_emoji_benchmark_free(int32_t *,size_t);

JNIEXPORT jintArray JNICALL Java_Oracle_parseNative(JNIEnv *env, jclass cls, jstring str, jint initial) {
    (void)cls;
    if (str == NULL) return NULL;
    jsize n=(*env)->GetStringLength(env,str);
    if(n<0 || n>65536) return NULL;
    const jchar *text=(*env)->GetStringChars(env,str,NULL);
    if(text==NULL) return NULL;
    size_t len=0;
    int32_t *data=r3_emoji_benchmark_parse((const uint16_t*)text,(size_t)n,(int32_t)initial,&len);
    (*env)->ReleaseStringChars(env,str,text);
    if(data==NULL || len>INT_MAX) {
        r3_emoji_benchmark_free(data,len);
        return NULL;
    }
    jintArray result=(*env)->NewIntArray(env,(jsize)len);
    if(result) (*env)->SetIntArrayRegion(env,result,0,(jsize)len,(const jint*)data);
    r3_emoji_benchmark_free(data,len);
    return result;
}
