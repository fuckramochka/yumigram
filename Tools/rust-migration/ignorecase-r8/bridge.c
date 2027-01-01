#include <jni.h>
#include <stdint.h>
#include <stddef.h>
extern ptrdiff_t test_folded_index(const uint16_t *,size_t,const uint16_t *,size_t);
JNIEXPORT jint JNICALL Java_IndexNative_indexOf(JNIEnv *e,jclass type,jcharArray a,jcharArray b){
 (void)type;if(!a||!b)return -1;jsize n=(*e)->GetArrayLength(e,a),m=(*e)->GetArrayLength(e,b);
 if(m==0)return 0;
 if(n<m)return -1;
 jchar *x=(*e)->GetCharArrayElements(e,a,NULL);if(!x)return -1;
 jchar *q=(*e)->GetCharArrayElements(e,b,NULL);if(!q){(*e)->ReleaseCharArrayElements(e,a,x,JNI_ABORT);return -1;}
 ptrdiff_t result=test_folded_index(x,(size_t)n,q,(size_t)m);
 (*e)->ReleaseCharArrayElements(e,b,q,JNI_ABORT);(*e)->ReleaseCharArrayElements(e,a,x,JNI_ABORT);return (jint)result;
}
