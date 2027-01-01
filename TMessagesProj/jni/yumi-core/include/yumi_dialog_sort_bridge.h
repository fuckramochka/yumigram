#ifndef YUMI_DIALOG_SORT_BRIDGE_H
#define YUMI_DIALOG_SORT_BRIDGE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#if !defined(__GNUC__) && !defined(__clang__)
#error "Yumi dialog sort ABI requires ELF weak symbols"
#endif
#define YUMI_DIALOG_SORT_MAX_ROWS 20000u
/* keys exactly 2*count i64, out count distinct caller-owned i32.
 * Return count on success, -1 on any invalid input. */
ptrdiff_t yumi_core_dialog_sort_v1(const int64_t*keys,size_t count,int32_t filter_order,int32_t*out,size_t out_len) __attribute__((weak));
#ifdef __cplusplus
}
#endif
#endif
