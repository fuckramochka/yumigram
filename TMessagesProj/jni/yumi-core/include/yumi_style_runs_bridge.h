#ifndef YUMI_STYLE_RUNS_BRIDGE_H
#define YUMI_STYLE_RUNS_BRIDGE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if !defined(__GNUC__) && !defined(__clang__)
#error "Yumi style-run ABI requires ELF weak symbols"
#endif
#define YUMI_STYLE_MAX_ENTITIES 1000u
#define YUMI_STYLE_MAX_RUNS 1000u
#define YUMI_STYLE_OUT_ITEMS (2u+4u*YUMI_STYLE_MAX_RUNS)
/* rows count*4, out exactly YUMI_STYLE_OUT_ITEMS distinct caller-owned
 * i32 items. Return written item count, -1 for Java fallback. */
ptrdiff_t yumi_core_style_runs_v1(const int32_t *rows,size_t count,int32_t *out,size_t out_len) __attribute__((weak));
#ifdef __cplusplus
}
#endif
#endif
