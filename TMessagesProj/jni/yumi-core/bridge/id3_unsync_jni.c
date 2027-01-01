/* Bounded scratch-only JNI; no pinned Java array or retained media state. */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include "../include/yumi_core_bridge.h"
#include "../include/id3_unsync_bridge.h"

_Static_assert(sizeof(jbyte) == sizeof(uint8_t), "ID3 JNI byte width");

JNIEXPORT jint JNICALL Java_org_telegram_messenger_audioinfo_mp3_Id3Unsynchronization_nativeCompact(
        JNIEnv* env, jclass clazz, jbyteArray input) {
    (void)clazz;
    if (!input || !yumi_core_abi_version || yumi_core_abi_version() != YUMI_CORE_ABI_VERSION
            || !yumi_core_id3_unsync_v1) return -1;
    const jsize n = (*env)->GetArrayLength(env, input);
    if (n < 0 || (size_t)n > YUMI_CORE_ID3_UNSYNC_MAX_BYTES) return -1;
    if (!n) return 0;
    uint8_t* bytes = (uint8_t*)malloc((size_t)n);
    if (!bytes) return -1; // Java fallback without any mutation or extra Java allocation.
    (*env)->GetByteArrayRegion(env, input, 0, n, (jbyte*)bytes);
    if ((*env)->ExceptionCheck(env)) { free(bytes); return -1; }
    int32_t written = yumi_core_id3_unsync_v1(bytes, (size_t)n);
    // Only a successful complete prefix is published. The legacy loop writes
    // no index at or beyond the resulting length; leave that tail untouched.
    if (written >= 0 && written < n) {
        (*env)->SetByteArrayRegion(env, input, 0, (jsize)written, (const jbyte*)bytes);
        if ((*env)->ExceptionCheck(env)) written = -1;
    }
    free(bytes);
    return (written >= 0 && written <= n) ? written : -1;
}
