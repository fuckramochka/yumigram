#ifndef YUMI_EMOJI_BRIDGE_H
#define YUMI_EMOJI_BRIDGE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if !defined(__GNUC__) && !defined(__clang__)
#error "Yumi emoji ABI requires ELF weak symbols"
#endif
#define YUMI_EMOJI_INPUT_MAX 16384u
#define YUMI_EMOJI_TABLE_MAX 512u
#define YUMI_EMOJI_HEADER_ITEMS 4u
/* Optional symbol: existing ABI v1 archives without this capability must
 * load and fall back to Java. All arrays caller-owned and non-overlapping.
 * out_len exactly 4+5*input_len. Return number of written int32 items, or -1. */
ptrdiff_t yumi_core_emoji_parse_utf16_v1(
    const uint16_t *input,size_t input_len,const uint16_t *membership,size_t membership_len,
    int32_t has_counter,int32_t initial,int32_t *out,size_t out_len) __attribute__((weak));
#ifdef __cplusplus
}
#endif
#endif
