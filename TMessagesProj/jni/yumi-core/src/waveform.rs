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
    let stride = (total_samples / BUCKETS as u64).max(1);
    let mut peaks = [0_u16; BUCKETS];
    let mut current_peak = 0_u16;
    let mut bucket = 0_usize;

    for (index, &sample) in pcm.iter().enumerate() {
        // C's abs(sampleBuffer[i]) promotes int16_t to int before abs(), so
        // -32768 becomes the representable positive magnitude 32768.
        let magnitude = i32::from(sample).unsigned_abs() as u16;
        current_peak = current_peak.max(magnitude);
        if (index as u64) % stride == 0 {
            if bucket < BUCKETS {
                peaks[bucket] = current_peak;
                bucket += 1;
            }
            current_peak = 0;
        }
    }

    // Preserve C's float scaling/conversion behavior for the baseline contract.
    let sum: i64 = peaks.iter().map(|&v| i64::from(v)).sum();
    let mut normalization_peak = ((sum as f32 * 1.8_f32) / BUCKETS as f32) as u16;
    normalization_peak = normalization_peak.max(2500);

    let mut packed = [0_u8; 63];
    for (index, &sample) in peaks.iter().enumerate() {
        let clamped = sample.min(normalization_peak);
        let value = (u32::from(clamped) * 31 / u32::from(normalization_peak)).min(31);
        let bit_offset = index * BITS_PER_BUCKET;
        let byte_index = bit_offset / 8;
        let shift = bit_offset % 8;
        let bits = (value as u16) << shift;
        packed[byte_index] |= bits as u8;
        // The C destination is allocated with four zero padding bytes, and the
        // returned 63-byte range keeps the high bits of the last complete value.
        if byte_index + 1 < packed.len() {
            packed[byte_index + 1] |= (bits >> 8) as u8;
        }
    }
    packed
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
