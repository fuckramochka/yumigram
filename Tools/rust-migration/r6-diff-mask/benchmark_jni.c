/* Host-only JNI adapter, not an application native capability. */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
extern int32_t r6_diff_mask(const uint16_t*,size_t,uint16_t*);
JNIEXPORT jstring JNICALL Java_org_telegram_ui_Components_DiffMaskTest_maskNative(JNIEnv*env,jclass cls,jstring text){
    (void)cls;
    if(!text)return NULL;
    jsize n=(*env)->GetStringLength(env,text);
    if(n<0 || n>65536)return NULL;
    const jchar* in=n?(*env)->GetStringChars(env,text,NULL):NULL;
    if(n&&!in)return NULL;
    jchar* out=n?malloc((size_t)n*sizeof(jchar)):NULL;
    jstring result=NULL;
    if((!n||out)&&r6_diff_mask((const uint16_t*)in,(size_t)n,(uint16_t*)out)==0){
        static const jchar empty=0;
        result=(*env)->NewString(env,n?out:&empty,n);
    }
    if(in)(*env)->ReleaseStringChars(env,text,in);
    free(out);return result;
}
