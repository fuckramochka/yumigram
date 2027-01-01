#ifndef YUMI_CORE_CAPTION_PCM_BRIDGE_H
#define YUMI_CORE_CAPTION_PCM_BRIDGE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define YUMI_CORE_CAPTION_PCM_INPUT_MAX 262144u
#define YUMI_CORE_CAPTION_PCM_OUTPUT_MAX 65536u
/* Optional ABI v1. Caller-owned synchronous buffers, aligned and non-aliasing.
 * input/output counts in PCM16/f32 elements. swap selects opposite native
 * byte order input. The exact Java residual f64 phase is returned in new_pos
 * only on success. A negative count rejects; scratch contents on rejection
 * must not be published. No codec, decoder or ASR state retained. */
int32_t yumi_core_caption_pcm_v1(const int16_t *input, size_t input_len, uint8_t swap,
        uint32_t rate, uint32_t ch, double pos, float *out, size_t out_len,
        double *new_pos) __attribute__((weak));
#ifdef __cplusplus
}
#endif
#endif
