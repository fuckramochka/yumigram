#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
extern ptrdiff_t test_translit(const uint16_t *,size_t,uint8_t,uint16_t *,size_t);
static jstring convert(JNIEnv *e,jstring src,jboolean ru){
 if(!src)return NULL;
 jsize n=(*e)->GetStringLength(e,src);
 if(n==0)return src;
 if(n<0||n>1000000)return NULL;
 const jchar *in=(*e)->GetStringChars(e,src,NULL);
 if(!in)return NULL;
 size_t cap=(size_t)n*3;
 jchar *out=malloc(cap*sizeof(jchar));
 ptrdiff_t written=out?test_translit(in,(size_t)n,(uint8_t)(ru!=0),out,cap):-1;
 (*e)->ReleaseStringChars(e,src,in);
 jstring result=written==-2?src:written>=0&&written<=(ptrdiff_t)cap?(*e)->NewString(e,out,(jsize)written):NULL;
 free(out);return result;
}
JNIEXPORT jstring JNICALL Java_TranslitNative_one(JNIEnv *e,jclass c,jstring src,jboolean ru){(void)c;return convert(e,src,ru);}
JNIEXPORT jobjectArray JNICALL Java_TranslitNative_batch(JNIEnv *e,jclass c,jobjectArray src,jboolean ru){
 (void)c;if(!src)return NULL;
 jsize n=(*e)->GetArrayLength(e,src); if(n<0||n>100000)return NULL;
 jclass stringClass=(*e)->FindClass(e,"java/lang/String");if(!stringClass)return NULL;
 jobjectArray out=(*e)->NewObjectArray(e,n,stringClass,NULL);(*e)->DeleteLocalRef(e,stringClass);if(!out)return NULL;
 for(jsize i=0;i<n;i++){
  jstring in=(jstring)(*e)->GetObjectArrayElement(e,src,i);
  if((*e)->ExceptionCheck(e))return NULL;
  jstring converted=convert(e,in,ru);
  if((*e)->ExceptionCheck(e)||(!converted&&in))return NULL;
  (*e)->SetObjectArrayElement(e,out,i,converted);
  if(converted&&converted!=in)(*e)->DeleteLocalRef(e,converted);
  if(in)(*e)->DeleteLocalRef(e,in);
  if((*e)->ExceptionCheck(e))return NULL;
 }
 return out;
}
