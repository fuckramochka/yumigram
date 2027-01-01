#ifndef YUMI_CORE_IMAGE_SOFTLIGHT_H
#define YUMI_CORE_IMAGE_SOFTLIGHT_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if defined(__GNUC__) && !defined(YUMI_CORE_IMAGE_SOFTLIGHT_STRONG)
#define YUMI_IMAGE_SOFTLIGHT_OPTIONAL __attribute__((weak))
#else
#define YUMI_IMAGE_SOFTLIGHT_OPTIONAL
#endif
extern uint32_t yumi_core_abi_version(void) YUMI_IMAGE_SOFTLIGHT_OPTIONAL;
// Exact partially transparent constant tint using original 256-byte LUT rows.
// Invalid argument/composition returns -1 without output modification.
extern int32_t yumi_core_softlight_partial_v1(
    const uint8_t*src,size_t src_len,uint8_t*dst,size_t dst_len,
    uint32_t width,uint32_t height,size_t src_stride,size_t dst_stride,
    const uint8_t*sl_r,const uint8_t*sl_g,const uint8_t*sl_b,
    const uint8_t*lerp,const uint8_t*inverse_lerp
) YUMI_IMAGE_SOFTLIGHT_OPTIONAL;
#undef YUMI_IMAGE_SOFTLIGHT_OPTIONAL
#ifdef __cplusplus
}
#endif
#endif
