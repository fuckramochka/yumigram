#ifndef YUMI_CORE_IMAGE_CDT_H
#define YUMI_CORE_IMAGE_CDT_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct YumiCdtTileCuts {
    uint32_t x[5];
    uint32_t y[5];
} YumiCdtTileCuts;

#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_CDT_STRONG)
#define YUMI_IMAGE_CDT_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_CDT_OPTIONAL
#endif

extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_CDT_OPTIONAL;
// Exact 4x4x256 histogram of byte 2 in each HSV/RGBA pixel. Owner computes
// legacy floating-point tile boundaries. 0 success, -1 invalid input with
// untouched output. Caller owns disjoint readable/writable buffers.
extern int32_t yumi_core_cdt_histogram_v1(
    const uint8_t *rgba, size_t rgba_len, uint32_t width, uint32_t height,
    const YumiCdtTileCuts *cuts, uint32_t *hist, size_t hist_len
) YUMI_IMAGE_CDT_OPTIONAL;

#undef YUMI_IMAGE_CDT_OPTIONAL

#ifdef __cplusplus
}
#endif

#endif
