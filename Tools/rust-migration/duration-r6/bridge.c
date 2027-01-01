#include <jni.h>
#include <stdint.h>
#include <stddef.h>
extern ptrdiff_t test_duration_format(int32_t,int32_t,int32_t,int32_t,uint8_t *,size_t);
JNIEXPORT jstring JNICALL Java_DurationNative_format(JNIEnv *e,jclass cls,jint mode,jint p,jint d,jint flags){
 (void)cls;uint8_t output[96];ptrdiff_t n=test_duration_format(mode,p,d,flags,output,sizeof(output));
 return n>=0&&n<(ptrdiff_t)sizeof(output)?(*e)->NewStringUTF(e,(const char *)output):NULL;
}
