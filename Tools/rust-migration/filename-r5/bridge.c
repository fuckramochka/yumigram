#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
extern ptrdiff_t test_filename_sanitize(const uint16_t *,size_t,uint16_t *,size_t);
JNIEXPORT jstring JNICALL Java_FilenameNative_fixFileName(JNIEnv *e,jclass type,jstring src){
 (void)type;if(!src)return NULL;jsize n=(*e)->GetStringLength(e,src);
 if(n==0)return src;
 if(n<0||n>1000000)return NULL;
 const jchar *in=(*e)->GetStringChars(e,src,NULL);if(!in)return NULL;
 jchar *out=malloc((size_t)n*sizeof(jchar));ptrdiff_t written=out?test_filename_sanitize(in,(size_t)n,out,(size_t)n):-1;
 (*e)->ReleaseStringChars(e,src,in);
 jstring result=written==-2?src:written>=0&&written<=n?(*e)->NewString(e,out,(jsize)written):NULL;
 free(out);return result;
}
