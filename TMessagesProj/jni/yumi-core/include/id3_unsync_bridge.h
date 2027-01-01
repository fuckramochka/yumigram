#ifndef YUMI_CORE_ID3_UNSYNC_BRIDGE_H
#define YUMI_CORE_ID3_UNSYNC_BRIDGE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define YUMI_CORE_ID3_UNSYNC_MAX_BYTES (8u * 1024u * 1024u)
/* Optional ABI-v1 extension. Compacts caller-owned scratch bytes in place,
 * preserving original previous-byte semantics and unchanged tail. Returns
 * the number of valid prefix bytes; -1 rejects before any mutation. */
int32_t yumi_core_id3_unsync_v1(uint8_t *bytes, size_t len) __attribute__((weak));
#ifdef __cplusplus
}
#endif
#endif
