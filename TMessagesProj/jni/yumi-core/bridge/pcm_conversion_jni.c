/* Optional direct PCM converter: no allocator or Java object escapes the call. */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include "../include/yumi_core_bridge.h"
#include "../include/pcm_conversion_bridge.h"

_Static_assert(sizeof(jshort) == sizeof(int16_t), "PCM JNI width");

static int pcm_available(void) {
    return yumi_core_abi_version && yumi_core_abi_version() == YUMI_CORE_ABI_VERSION
        && yumi_core_pcm_convert_v1;
}

JNIEXPORT jboolean JNICALL Java_org_telegram_messenger_video_PcmConversionNative_nativeAvailable(
        JNIEnv* env, jclass clazz) {
    (void)env; (void)clazz;
    return pcm_available() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL Java_org_telegram_messenger_video_PcmConversionNative_nativeConvert(
        JNIEnv* env, jclass clazz, jobject input, jint input_position, jint input_length, jboolean swap,
        jint input_rate, jint input_channels, jobject output, jint output_length, jint output_rate, jint output_channels) {
    (void)clazz;
    if (!pcm_available() || !input || !output || input_position < 0 || input_length <= 0 || output_length <= 0 ||
        (size_t)input_length > YUMI_CORE_PCM_MAX_SHORTS || (size_t)output_length > YUMI_CORE_PCM_MAX_SHORTS ||
        input_rate <= 0 || output_rate <= 0 || input_channels <= 0 || output_channels <= 0) return -1;
    const jlong input_capacity = (*env)->GetDirectBufferCapacity(env, input);
    const jlong output_capacity = (*env)->GetDirectBufferCapacity(env, output);
    if (input_capacity < (jlong)input_position + input_length || output_capacity != output_length) return -1;
    // A read-only direct mapping can be backed by read-only OS pages, even
    // though JNI can obtain its address. Reject before dereferencing output.
    jclass output_class = (*env)->GetObjectClass(env, output);
    if (!output_class) return -1;
    jmethodID is_read_only = (*env)->GetMethodID(env, output_class, "isReadOnly", "()Z");
    (*env)->DeleteLocalRef(env, output_class);
    if (!is_read_only) return -1; // Preserve pending JNI exception, if any.
    jboolean read_only = (*env)->CallBooleanMethod(env, output, is_read_only);
    if ((*env)->ExceptionCheck(env) || read_only) return -1;
    void* input_address = (*env)->GetDirectBufferAddress(env, input);
    void* output_address = (*env)->GetDirectBufferAddress(env, output);
    /* A direct view may begin at an odd byte offset. Preserve its Java route
     * rather than assume every platform permits unaligned i16 accesses. */
    if (!input_address || !output_address || ((uintptr_t)input_address & 1) || ((uintptr_t)output_address & 1)
        || (uintptr_t)input_address > UINTPTR_MAX - (size_t)input_position * 2) return -1;
    const int16_t* in = (const int16_t*) ((const uint8_t*)input_address + (size_t)input_position * 2);
    return yumi_core_pcm_convert_v1(in, (size_t)input_length, swap ? 1 : 0, (uint32_t)input_rate,
        (uint32_t)input_channels, output_address, (size_t)output_length, (uint32_t)output_rate, (uint32_t)output_channels);
}
