#ifndef YUMI_CORE_PCM_CONVERSION_BRIDGE_H
#define YUMI_CORE_PCM_CONVERSION_BRIDGE_H
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define YUMI_CORE_PCM_MAX_SHORTS (1u << 20)

/* Optional extension of ABI v1. input_len and output_len count i16 elements,
 * not bytes. Caller owns aligned, non-overlapping buffers for this synchronous
 * call only; output_len must be the exact reserved Java converter capacity.
 * swap selects non-native endian input. Output is native endian. On success,
 * returns the number of written shorts; -1 requests the existing Java route.
 * No buffer ownership transfer or persistent mutable native state. */
int32_t yumi_core_pcm_convert_v1(const int16_t *input, size_t input_len,
        uint8_t swap, uint32_t input_rate, uint32_t input_channels,
        int16_t *output, size_t output_len, uint32_t output_rate,
        uint32_t output_channels) __attribute__((weak));

#ifdef __cplusplus
}
#endif
#endif
