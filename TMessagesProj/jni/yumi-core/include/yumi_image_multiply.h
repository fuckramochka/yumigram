#ifndef YUMI_CORE_IMAGE_MULTIPLY_H
#define YUMI_CORE_IMAGE_MULTIPLY_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_MULTIPLY_STRONG)
#define YUMI_IMAGE_MULTIPLY_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_MULTIPLY_OPTIONAL
#endif
extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_MULTIPLY_OPTIONAL;
// Exact local RGBA scale. Owner verifies multiplier's LUT equality first.
// Unsupported CPU/invalid range returns -1 without output writes.
extern int32_t yumi_core_rgba_multiply_v1(
    const uint8_t*src,size_t src_len,uint8_t*dst,size_t dst_len,
    uint32_t width,uint32_t height,size_t src_stride,size_t dst_stride,uint32_t multiplier
) YUMI_IMAGE_MULTIPLY_OPTIONAL;
#undef YUMI_IMAGE_MULTIPLY_OPTIONAL
#ifdef __cplusplus
}
#endif
#endif
