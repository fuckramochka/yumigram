#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stddef.h>
extern int32_t test_settings_evaluate(const int32_t *,size_t,const int32_t *,size_t,int32_t *,size_t);
JNIEXPORT jintArray JNICALL Java_Prepared_nativeScores(JNIEnv *e,jclass c,jintArray corpus,jintArray query,jint rows) {
  (void)c;
  if (!corpus||!query||rows<=0||rows>100000) return NULL;
  jsize cl=(*e)->GetArrayLength(e,corpus), ql=(*e)->GetArrayLength(e,query);
  if(cl<=0||cl>32000000||ql<=0||ql>1000000) return NULL;
  jint *ca=(*e)->GetIntArrayElements(e,corpus,NULL),*qa=NULL;
  if(!ca)return NULL;
  qa=(*e)->GetIntArrayElements(e,query,NULL);
  jint *o=qa?malloc((size_t)rows*sizeof(jint)):NULL;
  jintArray out=NULL;
  if(o&&test_settings_evaluate(ca,(size_t)cl,qa,(size_t)ql,o,(size_t)rows)==0){
     out=(*e)->NewIntArray(e,rows);
     if(out)(*e)->SetIntArrayRegion(e,out,0,rows,o);
  }
  free(o);
  if(qa)(*e)->ReleaseIntArrayElements(e,query,qa,JNI_ABORT);
  (*e)->ReleaseIntArrayElements(e,corpus,ca,JNI_ABORT);
  return out;
}
