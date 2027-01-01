/* Optional versioned Rust kernels; a missing or incompatible prebuilt
 * returns null so the production Java owner can execute its legacy path. */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include "../include/yumi_core_bridge.h"

_Static_assert(sizeof(jchar) == sizeof(uint16_t), "UTF-16 JNI width");
_Static_assert(sizeof(jint) == sizeof(int32_t), "int JNI width");
_Static_assert(sizeof(jboolean) == sizeof(uint8_t), "boolean JNI width");
_Static_assert(sizeof(jbyte) == sizeof(uint8_t), "byte JNI width");

static int has_abi_v1(void) {
    return yumi_core_abi_version && yumi_core_abi_version() == YUMI_CORE_ABI_VERSION;
}

JNIEXPORT jbyteArray JNICALL
Java_org_telegram_ui_music_LrcParser_nativeParseLrc(JNIEnv *env, jclass clazz, jbyteArray input) {
    (void) clazz;
    if (!input || !has_abi_v1() || !yumi_core_lrc_parse_v1 || !yumi_core_free_bytes_v1) return NULL;
    jsize len = (*env)->GetArrayLength(env, input);
    if (len < 0 || (size_t) len > YUMI_CORE_LRC_INPUT_MAX) return NULL;
    jbyte *in = len ? (*env)->GetByteArrayElements(env, input, NULL) : NULL;
    if (len && !in) return NULL;  // preserve pending Java OOM if any
    uint8_t *out = NULL;
    size_t out_len = 0;
    int32_t status = yumi_core_lrc_parse_v1((const uint8_t *) in, (size_t) len, &out, &out_len);
    if (in) (*env)->ReleaseByteArrayElements(env, input, in, JNI_ABORT);

    jbyteArray result = NULL;
    if (status == 0 && out && out_len > 0 && out_len <= YUMI_CORE_LRC_OUTPUT_MAX) {
        result = (*env)->NewByteArray(env, (jsize) out_len);
        if (result) (*env)->SetByteArrayRegion(env, result, 0, (jsize) out_len, (const jbyte *) out);
        if ((*env)->ExceptionCheck(env)) result = NULL;
    }
    /* Under the C ABI a successful parse owns the only allocation. */
    if (status == 0 && out) yumi_core_free_bytes_v1(out, out_len);
    return result;
}

JNIEXPORT jintArray JNICALL
Java_org_telegram_ui_music_MusicLibraryFilter_projectNative(
        JNIEnv *env, jclass clazz, jcharArray text, jintArray offsets,
        jintArray groups, jbooleanArray downloaded, jcharArray query,
        jint category, jint selected_group) {
    (void) clazz;
    if (!text || !offsets || !groups || !downloaded || !query ||
            !has_abi_v1() || !yumi_core_music_project_utf16_v1) return NULL;
    jsize n = (*env)->GetArrayLength(env, groups);
    jsize text_len = (*env)->GetArrayLength(env, text);
    jsize query_len = (*env)->GetArrayLength(env, query);
    if (n < 0 || text_len < 0 || query_len < 0 ||
            (size_t) n > YUMI_CORE_MUSIC_ROWS_MAX ||
            (size_t) text_len > YUMI_CORE_MUSIC_TEXT_MAX ||
            (size_t) query_len > YUMI_CORE_MUSIC_QUERY_MAX ||
            (*env)->GetArrayLength(env, offsets) != n + 1 ||
            (*env)->GetArrayLength(env, downloaded) != n) return NULL;

    size_t capacity = 2u * (size_t) n;
    jint *out = capacity ? (jint *) malloc(capacity * sizeof(*out)) : NULL;
    if (capacity && !out) return NULL;

    jchar *text_data = NULL, *query_data = NULL;
    jint *offset_data = NULL, *group_data = NULL;
    jboolean *download_data = NULL;
    jintArray result = NULL;
    if (text_len && !(text_data = (*env)->GetCharArrayElements(env, text, NULL))) goto cleanup;
    if (!(offset_data = (*env)->GetIntArrayElements(env, offsets, NULL))) goto cleanup;
    if (n && !(group_data = (*env)->GetIntArrayElements(env, groups, NULL))) goto cleanup;
    if (n && !(download_data = (*env)->GetBooleanArrayElements(env, downloaded, NULL))) goto cleanup;
    if (query_len && !(query_data = (*env)->GetCharArrayElements(env, query, NULL))) goto cleanup;

    /* No critical JNI pins or callbacks; this should run on a background
     * projection owner. All Java input arrays are read-only. */
    ptrdiff_t written = yumi_core_music_project_utf16_v1(
        (const uint16_t *) text_data, (size_t) text_len, (const int32_t *) offset_data,
        (size_t) n, (const int32_t *) group_data, (const uint8_t *) download_data,
        (const uint16_t *) query_data, (size_t) query_len, (int32_t) category,
        (int32_t) selected_group, (int32_t *) out, capacity);

    if (written >= 0 && (size_t) written <= capacity && written % 2 == 0) {
        result = (*env)->NewIntArray(env, (jsize) written);
        if (result && written > 0) (*env)->SetIntArrayRegion(env, result, 0, (jsize) written, out);
        if ((*env)->ExceptionCheck(env)) result = NULL;
    }

cleanup:
    if (query_data) (*env)->ReleaseCharArrayElements(env, query, query_data, JNI_ABORT);
    if (download_data) (*env)->ReleaseBooleanArrayElements(env, downloaded, download_data, JNI_ABORT);
    if (group_data) (*env)->ReleaseIntArrayElements(env, groups, group_data, JNI_ABORT);
    if (offset_data) (*env)->ReleaseIntArrayElements(env, offsets, offset_data, JNI_ABORT);
    if (text_data) (*env)->ReleaseCharArrayElements(env, text, text_data, JNI_ABORT);
    free(out);
    return result;
}
