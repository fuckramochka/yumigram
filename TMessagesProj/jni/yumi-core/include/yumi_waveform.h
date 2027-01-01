#ifndef YUMI_CORE_WAVEFORM_H
#define YUMI_CORE_WAVEFORM_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Caller-owned, zero-initialized once per legacy Opus decode. The state
// contains no pointers and is independent of Java, files, or callbacks.
typedef struct YumiWaveformState {
    uint64_t sample_index;
    uint32_t bucket;
    uint16_t peak;
    uint16_t peaks[100];
    uint16_t reserved;
} YumiWaveformState;

// A legacy tgrust archive may omit the entire bridge. An experimental build
// that deliberately links the new symbols can define YUMI_CORE_WAVEFORM_STRONG.
#if defined(__GNUC__) && !defined(YUMI_CORE_WAVEFORM_STRONG)
#define YUMI_WAVEFORM_OPTIONAL __attribute__((weak))
#else
#define YUMI_WAVEFORM_OPTIONAL
#endif

extern uint32_t yumi_core_abi_version(void) YUMI_WAVEFORM_OPTIONAL;
// 0 = success; -1 = invalid argument or state. No state/output mutation on error.
// PCM count is exactly the legacy op_read loop count, not channels * frames.
extern int32_t yumi_core_waveform_accumulate_v1(YumiWaveformState *state, uint32_t stride,
    const int16_t *pcm, size_t count) YUMI_WAVEFORM_OPTIONAL;
extern int32_t yumi_core_waveform_pack_v1(const YumiWaveformState *state,
    uint16_t legacy_normalization_peak, uint8_t *out63) YUMI_WAVEFORM_OPTIONAL;

#undef YUMI_WAVEFORM_OPTIONAL

#ifdef __cplusplus
}
#endif

#endif
