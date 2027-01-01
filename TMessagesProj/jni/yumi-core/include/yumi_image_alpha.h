#ifndef YUMI_CORE_IMAGE_ALPHA_H
#define YUMI_CORE_IMAGE_ALPHA_H

#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_ALPHA_STRONG)
#define YUMI_IMAGE_ALPHA_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_ALPHA_OPTIONAL
#endif
extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_ALPHA_OPTIONAL;
// Exact RGBA alpha bytes with caller-owned disjoint source/destination.
// -1 means malformed input or no eligible SIMD backend; destination unchanged.
extern int32_t yumi_core_extract_alpha_v1(
    const uint8_t *rgba, size_t rgba_len, uint8_t *alpha, size_t alpha_len,
    uint32_t width, uint32_t height, size_t src_stride, size_t dst_stride
) YUMI_IMAGE_ALPHA_OPTIONAL;
#undef YUMI_IMAGE_ALPHA_OPTIONAL
#ifdef __cplusplus
}
#endif
#endif
