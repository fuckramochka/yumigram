/* Bounded optional path parser, not an XML parser or renderer. */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include "../include/yumi_core_bridge.h"
#include "../include/svg_path_bridge.h"

_Static_assert(sizeof(jchar) == sizeof(uint16_t), "UTF-16 JNI width");
_Static_assert(sizeof(jint) == sizeof(int32_t), "int JNI width");

JNIEXPORT jintArray JNICALL Java_org_telegram_messenger_yumigram_media_StaticSvgPathNative_nativeRead(
        JNIEnv* env, jclass clazz, jstring input) {
    (void)clazz;
    if (!input || !yumi_core_abi_version || yumi_core_abi_version() != YUMI_CORE_ABI_VERSION
            || !yumi_core_svg_path_v1) return NULL;
    jsize len = (*env)->GetStringLength(env, input);
    if (len <= 0 || (size_t)len > YUMI_CORE_SVG_PATH_INPUT_MAX) return NULL;
    const jchar* chars = (*env)->GetStringChars(env, input, NULL);
    if (!chars) return NULL;
    int32_t out[YUMI_CORE_SVG_PATH_OUTPUT_MAX];
    int32_t n = yumi_core_svg_path_v1((const uint16_t*)chars, (size_t)len, out, YUMI_CORE_SVG_PATH_OUTPUT_MAX);
    (*env)->ReleaseStringChars(env, input, chars);
    if (n <= 0 || (size_t)n > YUMI_CORE_SVG_PATH_OUTPUT_MAX) return NULL;
    jintArray result = (*env)->NewIntArray(env, n);
    if (result) (*env)->SetIntArrayRegion(env, result, 0, n, (const jint*)out);
    if ((*env)->ExceptionCheck(env)) return NULL;
    return result;
}
