#ifndef YUMI_CORE_IMAGE_AVERAGE_H
#define YUMI_CORE_IMAGE_AVERAGE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct YumiRgbaSums {
    uint32_t red;
    uint32_t green;
    uint32_t blue;
    uint32_t alpha;
} YumiRgbaSums;
#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_AVERAGE_STRONG)
#define YUMI_IMAGE_AVERAGE_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_AVERAGE_OPTIONAL
#endif

extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_AVERAGE_OPTIONAL;
// Exact unsigned RGBA sums. Source starts at region's first pixel, includes
// row strides and the final active row, and is disjoint from output.
extern int32_t yumi_core_rgba_region_sums_v1(
    const uint8_t *pixels, size_t input_len, uint32_t width, uint32_t height,
    size_t stride, YumiRgbaSums *out
) YUMI_IMAGE_AVERAGE_OPTIONAL;

#undef YUMI_IMAGE_AVERAGE_OPTIONAL

#ifdef __cplusplus
}
#endif

#endif
