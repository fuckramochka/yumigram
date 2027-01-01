#include <jni.h>
#include <stdint.h>
#include <stddef.h>
extern ptrdiff_t test_short_number(int32_t,uint8_t *,size_t,int32_t *);
JNIEXPORT jstring JNICALL Java_NumberNative_shortNumber(JNIEnv *e,jclass cls,jint n,jintArray rounded){
 (void)cls;if(rounded&&(*e)->GetArrayLength(e,rounded)==0)return NULL;
 uint8_t buf[48];int32_t val=0;ptrdiff_t k=test_short_number(n,buf,sizeof(buf),rounded?&val:NULL);
 if(k<0||k>=(ptrdiff_t)sizeof(buf))return NULL;
 if(rounded){jint j=val;(*e)->SetIntArrayRegion(e,rounded,0,1,&j);if((*e)->ExceptionCheck(e))return NULL;}
 return (*e)->NewStringUTF(e,(const char *)buf);
}
