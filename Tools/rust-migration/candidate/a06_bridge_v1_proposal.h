/*
 * PROPOSAL ONLY — A06 review artifact; not part of any build or exported ABI.
 *
 * This header sketches the smallest versioned query contract for discussion.
 * Numeric values, field layout, symbol name, and compatibility rules are NOT
 * approved. Do not include from production code or implement until an A06
 * amendment freezes this exact contract for a specific slice.
 *
 * No feature capability is defined here. A no-op B05 implementation would
 * advertise zero capabilities. Existing MTProto, wallet/UniFFI, and twidget
 * APIs remain outside this proposal.
 */
#ifndef YUMI_A06_BRIDGE_V1_PROPOSAL_H
#define YUMI_A06_BRIDGE_V1_PROPOSAL_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* Reserved for a future explicitly stateful slice. No handle operations are
 * proposed here: batch calls must not retain caller-owned pointers by default.
 */
typedef struct YumiCoreHandle YumiCoreHandle;

/* Draft status values only; must be frozen with the first slice contract. */
typedef int32_t YumiBridgeStatus;
enum {
    YUMI_BRIDGE_STATUS_OK = 0,
    YUMI_BRIDGE_STATUS_INVALID_ARGUMENT = 1,
    YUMI_BRIDGE_STATUS_UNSUPPORTED_ABI = 2,
    YUMI_BRIDGE_STATUS_UNSUPPORTED_CAPABILITY = 3
};

/* Draft buffer contract (not ABI approval): struct_size is the number of
 * readable/writable bytes the caller provides at that pointer. The caller
 * guarantees the first uint32_t is readable and that the reported byte count
 * is actually accessible. A callee may read only struct_size first; it must
 * reject a value smaller than sizeof(v1) before
 * reading the remaining fields. Larger values are accepted and tail bytes
 * are ignored. reserved_zero must be zero. All capability bits are zero for
 * the no-op handshake milestone.
 */
typedef struct YumiBridgeQuery {
    uint32_t struct_size;
    uint32_t required_major;
    uint32_t minimum_minor;
    uint32_t reserved_zero;
    uint64_t required_capabilities;
} YumiBridgeQuery;

typedef struct YumiBridgeInfo {
    uint32_t struct_size;
    uint32_t abi_major;
    uint32_t abi_minor;
    uint32_t reserved_zero;
    uint64_t capabilities;
} YumiBridgeInfo;

/* Pure query only: no allocation, retained pointers, account or UI effects.
 * Null pointers and undersized input/output buffers return INVALID_ARGUMENT.
 * On every non-OK return, out_info must remain byte-for-byte unchanged; on
 * success write exactly sizeof(YumiBridgeInfo), leaving any caller tail bytes
 * untouched. No partial result is permitted. These error rules are
 * draft semantics and require A06 approval along with the exact symbol/layout.
 */
YumiBridgeStatus yumi_bridge_query_abi(const YumiBridgeQuery *query,
                                       YumiBridgeInfo *out_info);

#ifdef __cplusplus
} /* extern "C" */
#endif

#endif /* YUMI_A06_BRIDGE_V1_PROPOSAL_H */
