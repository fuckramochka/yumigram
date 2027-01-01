#ifndef YUMI_CORE_IMAGE_INVERT_H
#define YUMI_CORE_IMAGE_INVERT_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct YumiImageInvertStats {
    uint32_t has_alpha;
    uint32_t matching; // certain matching pixels
    uint32_t ambiguous; // possible additional matches at saturation threshold
    uint32_t total;
} YumiImageInvertStats;

#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_INVERT_STRONG)
#define YUMI_IMAGE_INVERT_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_INVERT_OPTIONAL
#endif

extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_INVERT_OPTIONAL;
// 0 success, -1 invalid input. The caller owns the RGBA bytes and output,
// which must be disjoint. No mutation on rejection.
extern int32_t yumi_core_image_invert_stats_v1(
    const uint8_t *rgba, size_t pixel_count, YumiImageInvertStats *out
) YUMI_IMAGE_INVERT_OPTIONAL;

#undef YUMI_IMAGE_INVERT_OPTIONAL

#ifdef __cplusplus
}
#endif

#endif
