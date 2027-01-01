#ifndef YUMI_CORE_IMAGE_ALPHA_INVERT_H
#define YUMI_CORE_IMAGE_ALPHA_INVERT_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_ALPHA_INVERT_STRONG)
#define YUMI_IMAGE_ALPHA_INVERT_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_ALPHA_INVERT_OPTIONAL
#endif
extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_ALPHA_INVERT_OPTIONAL;
// Source/destination bpp 1 (ALPHA_8) or 4 (RGBA_8888), intensity 0..255.
// On invalid/unsupported input return -1 without mutating destination.
extern int32_t yumi_core_alpha_invert_v1(
    const uint8_t *src,size_t src_len,uint8_t *dst,size_t dst_len,
    uint32_t width,uint32_t height,size_t src_stride,size_t dst_stride,
    uint32_t src_bpp,uint32_t dst_bpp,uint32_t intensity
) YUMI_IMAGE_ALPHA_INVERT_OPTIONAL;
#undef YUMI_IMAGE_ALPHA_INVERT_OPTIONAL
#ifdef __cplusplus
}
#endif
#endif
