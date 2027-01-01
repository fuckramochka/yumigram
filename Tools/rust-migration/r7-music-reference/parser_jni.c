#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stddef.h>
extern int32_t music_reference_parse(const uint16_t*,size_t,const int32_t*,size_t,int64_t*);
JNIEXPORT jboolean JNICALL Java_org_telegram_ui_music_MusicReferenceProof_nativeParse(
        JNIEnv* env,jclass cls,jcharArray chars,jintArray offsets,jlongArray parsed){
    (void)cls;
    if(!chars||!offsets||!parsed)return JNI_FALSE;
    int n=(*env)->GetArrayLength(env,offsets)-1,nchars=(*env)->GetArrayLength(env,chars);
    if(n<=0||n>100000||nchars>4194304||(*env)->GetArrayLength(env,parsed)!=3*n)return JNI_FALSE;
    jchar *t=(*env)->GetCharArrayElements(env,chars,NULL);
    if(!t)return JNI_FALSE;
    jint *o=(*env)->GetIntArrayElements(env,offsets,NULL);
    if(!o){(*env)->ReleaseCharArrayElements(env,chars,t,JNI_ABORT);return JNI_FALSE;}
    jlong *p=malloc(sizeof(jlong)*3u*(size_t)n);
    int ok=p?music_reference_parse((const uint16_t*)t,(size_t)nchars,(const int32_t*)o,(size_t)n,(int64_t*)p):0;
    (*env)->ReleaseCharArrayElements(env,chars,t,JNI_ABORT);
    (*env)->ReleaseIntArrayElements(env,offsets,o,JNI_ABORT);
    if(ok==1)(*env)->SetLongArrayRegion(env,parsed,0,3*n,p);
    free(p);
    return ok==1&&!(*env)->ExceptionCheck(env)?JNI_TRUE:JNI_FALSE;
}
