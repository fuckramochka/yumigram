/* Optional QA emoji bridge: return null on unavailable/invalid output.
 * Existing legacy Java owner provides fallback. No retained pointers. */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include "../include/yumi_core_bridge.h"
#include "../include/yumi_emoji_bridge.h"

_Static_assert(sizeof(jchar)==sizeof(uint16_t),"UTF-16 width");
_Static_assert(sizeof(jint)==sizeof(int32_t),"JNI int width");

JNIEXPORT jintArray JNICALL Java_org_telegram_messenger_EmojiRustBridge_parseNative(
    JNIEnv *env,jclass clazz,jstring input,jcharArray membership,jboolean has_counter,jint initial) {
    (void)clazz;
    if(!input || !membership || !yumi_core_abi_version ||
        yumi_core_abi_version()!=YUMI_CORE_ABI_VERSION || !yumi_core_emoji_parse_utf16_v1) return NULL;
    jsize n=(*env)->GetStringLength(env,input);
    jsize m=(*env)->GetArrayLength(env,membership);
    if(n<0 || m<0 || (size_t)n>YUMI_EMOJI_INPUT_MAX || (size_t)m>YUMI_EMOJI_TABLE_MAX) return NULL;
    size_t capacity=YUMI_EMOJI_HEADER_ITEMS+5u*(size_t)n;
    jint *out=(jint*)malloc(capacity*sizeof(*out));
    if(!out)return NULL;
    const jchar *text=NULL;
    jchar *keys=NULL;
    jintArray result=NULL;
    if(n && !(text=(*env)->GetStringChars(env,input,NULL)))goto cleanup;
    if(m && !(keys=(*env)->GetCharArrayElements(env,membership,NULL)))goto cleanup;
    ptrdiff_t written=yumi_core_emoji_parse_utf16_v1((const uint16_t*)text,(size_t)n,
        (const uint16_t*)keys,(size_t)m,(int32_t)(has_counter!=0),(int32_t)initial,
        (int32_t*)out,capacity);
    if(written>=(ptrdiff_t)YUMI_EMOJI_HEADER_ITEMS && (size_t)written<=capacity) {
        result=(*env)->NewIntArray(env,(jsize)written);
        if(result)(*env)->SetIntArrayRegion(env,result,0,(jsize)written,out);
        if((*env)->ExceptionCheck(env))result=NULL;
    }
cleanup:
    if(keys)(*env)->ReleaseCharArrayElements(env,membership,keys,JNI_ABORT);
    if(text)(*env)->ReleaseStringChars(env,input,text);
    free(out);
    return result;
}
