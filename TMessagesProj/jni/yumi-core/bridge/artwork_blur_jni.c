/* Optional fixed-shape Rust artwork kernel. Unavailable/unsupported capability
 * leaves the Java input unmodified so the existing blur can run. */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stddef.h>
#include "../include/yumi_core_bridge.h"

_Static_assert(sizeof(jint) == sizeof(uint32_t), "ART pixel width");

/* Optional v1 addition; previous prebuilt bundles still link and load. */
extern int32_t yumi_core_artwork_blur_64x64_v1(uint32_t *, size_t) __attribute__((weak));

JNIEXPORT jboolean JNICALL Java_org_telegram_ui_music_ArtworkBlur_nativeBlur(
        JNIEnv *env, jclass clazz, jintArray argb, jint width, jint height, jint radius) {
    (void)clazz;
    if (argb == NULL || width != 64 || height != 64 || radius != 6
            || (*env)->GetArrayLength(env, argb) != 4096 || !yumi_core_abi_version
            || yumi_core_abi_version() != YUMI_CORE_ABI_VERSION || !yumi_core_artwork_blur_64x64_v1) {
        return JNI_FALSE;
    }
    /* Bounded owner-local copy, no Java array pins or cross-call handles. */
    jint *pixels = malloc(4096 * sizeof(*pixels));
    if (!pixels) return JNI_FALSE;
    (*env)->GetIntArrayRegion(env, argb, 0, 4096, pixels);
    if ((*env)->ExceptionCheck(env)) {
        free(pixels);
        return JNI_FALSE;
    }
    int32_t ok = yumi_core_artwork_blur_64x64_v1((uint32_t *)pixels, 4096);
    if (ok == 1) (*env)->SetIntArrayRegion(env, argb, 0, 4096, pixels);
    free(pixels);
    return ok == 1 && !(*env)->ExceptionCheck(env) ? JNI_TRUE : JNI_FALSE;
}
