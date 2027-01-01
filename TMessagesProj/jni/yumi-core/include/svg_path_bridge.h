#ifndef YUMI_CORE_SVG_PATH_BRIDGE_H
#define YUMI_CORE_SVG_PATH_BRIDGE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define YUMI_CORE_SVG_PATH_INPUT_MAX 4096u
#define YUMI_CORE_SVG_PATH_OUTPUT_MAX (128u * 7u)
/* Optional ABI-v1 extension. Input is UTF-16 code units, output is the exact
 * bounded flat sequence [command ASCII code, f32 raw bits...]. Caller owns
 * aligned non-overlapping input/output memory for the synchronous call.
 * Returns number of output i32 entries, or -1 on rejection. Partial output
 * on rejection is local scratch and must never be published. */
int32_t yumi_core_svg_path_v1(const uint16_t *input, size_t input_len,
        int32_t *out, size_t out_len) __attribute__((weak));
#ifdef __cplusplus
}
#endif
#endif
