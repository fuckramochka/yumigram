//! Pure PCM-to-Telegram-waveform math copied from `jni/audio.c::getWaveform`.
//! Opus file opening/decoding and JNI ownership are deliberately outside this crate.

const BUCKETS: usize = 100;
const BITS_PER_BUCKET: usize = 5;

/// Aggregate decoded signed 16-bit PCM and pack it into the legacy 100-value,
/// five-bit waveform representation. `total_samples` is the Opus-reported
/// duration in the same sample units used by the native caller.
///
/// This function mirrors the current C sampling rule, including floor division,
/// a minimum stride of one, sampling at global indices divisible by the stride,
/// and zero-filled buckets when fewer than 100 samples are emitted.
pub fn waveform_from_pcm(pcm: &[i16], total_samples: u64) -> [u8; 63] {
    let stride = ((total_samples / BUCKETS as u64) as i32).max(1) as u32;
    let mut state = WaveformState::default();
    state.accumulate(stride, pcm);
    state.pack()
}

/// C-compatible caller-owned streaming state. 216 bytes on Android ABIs.
/// No heap allocation, decoder ownership, or callback crosses the ABI.
#[repr(C)]
pub struct WaveformState {
    sample_index: u64,
    bucket: u32,
    peak: u16,
    peaks: [u16; BUCKETS],
    reserved: u16,
}

impl Default for WaveformState {
    fn default() -> Self {
        Self { sample_index: 0, bucket: 0, peak: 0, peaks: [0; BUCKETS], reserved: 0 }
    }
}

// Signed min/max then two scalar absolute values avoid the multi-instruction
// unsigned max/abs fallback on baseline x86 SSE2. ARM's NEON reduction is
// already efficient, so keep its native vectorizable abs/unsigned-max loop.
#[inline]
fn reduce_peak(seed: u16, samples: &[i16]) -> u16 {
    if seed >= 32768 {
        return seed;
    }
    #[cfg(any(target_arch = "x86", target_arch = "x86_64"))]
    {
        let mut lo = 0_i16;
        let mut hi = 0_i16;
        for &sample in samples {
            lo = lo.min(sample);
            hi = hi.max(sample);
        }
        seed.max(i32::from(lo).unsigned_abs() as u16).max(hi as u16)
    }
    #[cfg(not(any(target_arch = "x86", target_arch = "x86_64")))]
    {
        let mut peak = seed;
        for &sample in samples {
            peak = peak.max(i32::from(sample).unsigned_abs() as u16);
        }
        peak
    }
}

impl WaveformState {
    fn accumulate(&mut self, stride: u32, mut pcm: &[i16]) {
        let stride64 = u64::from(stride);
        if pcm.is_empty() {
            return;
        }
        if let Some(end) = self.sample_index.checked_add(pcm.len() as u64) {
            // Real decoder streams cannot wrap a u64 index. Run the ordinary
            // non-wrapping path using at most one initial modulo operation and
            // fixed-stride contiguous subsequent buckets.
            if self.bucket == BUCKETS as u32 {
                self.finish_full(stride64, pcm);
                return;
            }
            let phase = self.sample_index % stride64;
            let first = if phase == 0 { 1 } else { stride64 - phase + 1 } as usize;
            if pcm.len() < first {
                self.peak = reduce_peak(self.peak, pcm);
            } else {
                self.peaks[self.bucket as usize] = reduce_peak(self.peak, &pcm[..first]);
                self.bucket += 1;
                let tail = &pcm[first..];
                let stride = stride as usize;
                let complete = (tail.len() / stride).min(BUCKETS - self.bucket as usize);
                let consumed = complete * stride;
                for (dst, samples) in self.peaks[self.bucket as usize..self.bucket as usize + complete]
                    .iter_mut().zip(tail[..consumed].chunks_exact(stride)) {
                    *dst = reduce_peak(0, samples);
                }
                self.bucket += complete as u32;
                // A completed boundary reset the peak. Only the last partial
                // interval matters even if more than 100 boundaries followed.
                let trailing = tail.len() % stride;
                self.peak = reduce_peak(0, &tail[tail.len() - trailing..]);
            }
            self.sample_index = end;
            return;
        }
        // Rare u64 wrapping state admitted by the C ABI. Keep the exact
        // modulo-boundary path and split intervals at the wrap.
        let stride = stride64;
        while !pcm.is_empty() {
            if self.bucket == BUCKETS as u32 {
                self.finish_full(stride, pcm);
                return;
            }
            let phase = self.sample_index % stride;
            let to_boundary = if phase == 0 { 0 } else { stride - phase };
            let mut length = pcm.len().min((to_boundary + 1) as usize);
            // C's unsigned sampleIndex wraps at UINT64_MAX; split there as well.
            if let Some(until_wrap) = (u64::MAX - self.sample_index).checked_add(1) {
                length = length.min(until_wrap.min(usize::MAX as u64) as usize);
            }
            let (head, tail) = pcm.split_at(length);
            self.peak = reduce_peak(self.peak, head);
            if length as u64 == to_boundary + 1 {
                self.peaks[self.bucket as usize] = self.peak;
                self.bucket += 1;
                self.peak = 0;
            }
            self.sample_index = self.sample_index.wrapping_add(length as u64);
            pcm = tail;
        }
    }

    #[inline]
    fn finish_full(&mut self, stride: u64, pcm: &[i16]) {
        // Once all buckets are published, only the last partial interval can
        // affect observable state. The last sample's wrapped index modulo
        // stride is its distance from the latest boundary. A boundary in this
        // chunk resets the peak even across u64 wrap, otherwise carry it.
        let end = self.sample_index.wrapping_add(pcm.len() as u64);
        let trailing = end.wrapping_sub(1) % stride;
        if trailing < pcm.len() as u64 {
            self.peak = reduce_peak(0, &pcm[pcm.len() - trailing as usize..]);
        } else {
            self.peak = reduce_peak(self.peak, pcm);
        }
        self.sample_index = end;
    }

    // Isolated fixture convenience. Production retains C normalization:
    // Android CMake uses -ffast-math, which may round at different points
    // from Rust's strict float arithmetic for some valid sums.
    pub fn pack(&self) -> [u8; 63] {
        let sum: i64 = self.peaks.iter().map(|&v| i64::from(v)).sum();
        let peak = ((sum as f32 * 1.8_f32) / BUCKETS as f32) as u16;
        self.pack_with_peak(peak.max(2500))
    }

    fn pack_with_peak(&self, normalization_peak: u16) -> [u8; 63] {
        let mut packed = [0_u8; 63];
        for (index, &sample) in self.peaks.iter().enumerate() {
            let clamped = sample.min(normalization_peak);
            let value = (u32::from(clamped) * 31 / u32::from(normalization_peak)).min(31);
            let bit_offset = index * BITS_PER_BUCKET;
            let byte_index = bit_offset / 8;
            let shift = bit_offset % 8;
            let bits = (value as u16) << shift;
            packed[byte_index] |= bits as u8;
            // C's padded allocation returns exactly these same 63 bytes.
            if byte_index + 1 < packed.len() {
                packed[byte_index + 1] |= (bits >> 8) as u8;
            }
        }
        packed
    }
}


// The caller must provide live, aligned, non-overlapping pointers to a
// zero-initialized (then updated) state and exactly count readable i16s.
// Check all caller-controlled lengths before dereferencing input.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_waveform_accumulate_v1(
    state: *mut WaveformState, stride: u32, pcm: *const i16, count: usize,
) -> i32 {
    if state.is_null() || !state.is_aligned() || stride == 0 || count > 65536
        || (count != 0 && (pcm.is_null() || !pcm.is_aligned())) {
        return -1;
    }
    let state = unsafe { &mut *state };
    if state.bucket > BUCKETS as u32 || state.reserved != 0 {
        return -1;
    }
    let samples = if count == 0 { &[] } else { unsafe { std::slice::from_raw_parts(pcm, count) } };
    state.accumulate(stride, samples);
    0
}

// Same state ownership as accumulate; output points to 63 writable bytes,
// disjoint from the state. Publish only the fully packed result.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_waveform_pack_v1(
    state: *const WaveformState, normalization_peak: u16, out63: *mut u8,
) -> i32 {
    if state.is_null() || !state.is_aligned() || normalization_peak < 2500 || out63.is_null() {
        return -1;
    }
    let state = unsafe { &*state };
    if state.bucket > BUCKETS as u32 || state.reserved != 0 {
        return -1;
    }
    let packed = state.pack_with_peak(normalization_peak);
    unsafe { std::ptr::copy_nonoverlapping(packed.as_ptr(), out63, packed.len()) };
    0
}


#[cfg(test)]
mod tests {
    use super::*;

    fn unpack(packed: &[u8; 63], index: usize) -> u8 {
        let bit = index * 5;
        let word = u16::from(packed[bit / 8])
            | (u16::from(packed[bit / 8 + 1]) << 8);
        ((word >> (bit % 8)) & 31) as u8
    }

    #[test]
    fn empty_input_is_zero_waveform() {
        assert_eq!(waveform_from_pcm(&[], 0), [0; 63]);
    }

    #[test]
    fn minimum_stride_and_negative_full_scale_are_handled() {
        let result = waveform_from_pcm(&[-32768, 0, 1000], 99);
        assert_eq!(unpack(&result, 0), 31);
        assert_eq!(unpack(&result, 1), 0);
        assert_eq!(unpack(&result, 2), 12);
        assert!(result[62] & 0b1110_0000 == 0);
    }

    #[test]
    fn stride_uses_floor_total_samples_divided_by_100() {
        // total=250 gives stride=2; bucket 0 sees indices 0,1 and bucket 1 sees 2,3.
        let result = waveform_from_pcm(&[100, 900, 200, 400], 250);
        assert_eq!(unpack(&result, 0), 1);
        assert_eq!(unpack(&result, 1), 11);
        assert_eq!(unpack(&result, 2), 0);
    }

    #[test]
    fn emits_at_most_100_buckets_and_zero_fills_the_rest() {
        let pcm = vec![1000_i16; 205];
        let result = waveform_from_pcm(&pcm, 10_000); // stride=100, indices 0,100,200
        assert_eq!(unpack(&result, 0), 12);
        assert_eq!(unpack(&result, 1), 12);
        assert_eq!(unpack(&result, 2), 12);
        assert_eq!(unpack(&result, 3), 0);
        assert_eq!(unpack(&result, 99), 0);
    }
}
