#ifndef YUMI_CORE_BRIDGE_H
#define YUMI_CORE_BRIDGE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* libtgrust built before the optional bridge must still link and load. Each
 * native caller checks version and all relevant symbols before invoking them.
 * The Android bundle prelinks the whole Rust archive as a single object, so
 * these weak references resolve when present without requiring new prebuilts. */
#if defined(__GNUC__) || defined(__clang__)
#define YUMI_CORE_OPTIONAL __attribute__((weak))
#else
#error "Yumi optional ABI requires an ELF-compatible weak symbol implementation"
#endif

#define YUMI_CORE_ABI_VERSION 1u
#define YUMI_CORE_LRC_INPUT_MAX (256u * 1024u)
#define YUMI_CORE_LRC_OUTPUT_MAX (4u * 1024u * 1024u)
#define YUMI_CORE_MUSIC_ROWS_MAX 100000u
#define YUMI_CORE_MUSIC_TEXT_MAX (4u * 1024u * 1024u)
#define YUMI_CORE_MUSIC_QUERY_MAX (16u * 1024u)

/* On success returns the supported bridge version, never infers it from a
 * library filename. Missing symbol is tested before invocation. */
uint32_t yumi_core_abi_version(void) YUMI_CORE_OPTIONAL;

/* UTF-8 input, versioned LRC2 little-endian binary output (older archives LRC1). 0 = success; other
 * values mean fallback. On failure, valid out/out_len slots are set NULL/0. Success
 * returns an owned Rust allocation, released exactly once by free_bytes
 * with the exact returned length. No allocator crosses the JNI boundary. */
int32_t yumi_core_lrc_parse_v1(const uint8_t *input, size_t len,
        uint8_t **out, size_t *out_len) YUMI_CORE_OPTIONAL;
void yumi_core_free_bytes_v1(uint8_t *ptr, size_t len) YUMI_CORE_OPTIONAL;

/* All inputs are caller-owned, immutable arrays; offsets has count+1
 * entries, groups and downloaded count each, out exactly 2*count entries.
 * NULL is permitted only for zero-length slices. Inputs/output must not
 * alias. A nonnegative even return is the number of output int32_t items
 * (row-index/count pairs); -1 requests legacy fallback. */
ptrdiff_t yumi_core_music_project_utf16_v1(
        const uint16_t *text, size_t text_len, const int32_t *offsets,
        size_t count, const int32_t *groups, const uint8_t *downloaded,
        const uint16_t *query, size_t query_len, int32_t category,
        int32_t selected_group, int32_t *out, size_t out_len) YUMI_CORE_OPTIONAL;

#undef YUMI_CORE_OPTIONAL

#ifdef __cplusplus
}
#endif
#endif
