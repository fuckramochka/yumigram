//! Fused PCM16 remix and resample, preserving AudioBufferConverter's existing Java semantics.
//! Caller owns buffers; no persistent state, callback or allocation. Full frames only.
const MAX_SHORTS: usize = 1 << 20;
const MAX_RATE: u32 = 384_000;

#[derive(Debug, Copy, Clone)]
struct Plan { frames: usize, out_frames: usize, remix_shorts: usize, output_capacity: usize }

fn plan(input_len: usize, input_rate: u32, ic: usize, output_rate: u32, oc: usize) -> Option<Plan> {
    if input_len == 0 || input_len > MAX_SHORTS || !matches!(ic, 1 | 2 | 6)
        || !matches!(oc, 1 | 2) || input_len % ic != 0
        || input_rate == 0 || input_rate > MAX_RATE || output_rate == 0 || output_rate > MAX_RATE {
        return None;
    }
    let frames = input_len / ic;
    let remix_shorts = frames.checked_mul(oc)?;
    if remix_shorts > MAX_SHORTS { return None; }
    // Keep Java operation order: converter reserves shorts using multiply/divide;
    // resampler counts frames using the pre-divided ratio.
    let output_capacity = ((remix_shorts as f64 * output_rate as f64) / input_rate as f64).ceil() as usize;
    let output_capacity = output_capacity.checked_add(10)?;
    if output_capacity > MAX_SHORTS { return None; }
    let out_frames = (frames as f64 * (output_rate as f64 / input_rate as f64)).ceil() as usize;
    if out_frames.checked_mul(oc)? > output_capacity { return None; }
    Some(Plan { frames, out_frames, remix_shorts, output_capacity })
}

#[inline]
fn mix(input1: i16, input2: i16) -> i16 {
    let a = i32::from(input1) + 32768;
    let b = i32::from(input2) + 32768;
    let product = a.wrapping_mul(b); // Java signed-32 overflow is intentional parity.
    let mut m = if a < 32768 || b < 32768 { product / 32768 }
               else { 2 * (a + b) - product / 32768 - 65535 };
    if m == 65536 { m = 65535; }
    (m - 32768) as i16
}

#[inline]
fn sample(input: &[i16], index: usize, swap: bool) -> i16 {
    let value = input[index];
    if swap { value.swap_bytes() } else { value }
}

#[inline]
fn frame(input: &[i16], src_frame: usize, ic: usize, oc: usize, swap: bool, output: &mut [i16], dst_frame: usize) {
    let src = src_frame * ic;
    let dst = dst_frame * oc;
    let left = sample(input, src, swap);
    let right = if ic == 1 { left } else { sample(input, src + 1, swap) };
    if oc == 1 { output[dst] = if ic == 1 { left } else { mix(left, right) }; }
    else { output[dst] = left; output[dst + 1] = right; }
}

#[inline]
fn ratio(remaining: usize, all: usize) -> f32 { remaining as f32 / all as f32 }

/// Maintains the exact signed cross-product difference incrementally. Counts
/// and totals are at most 2^20 and therefore exactly representable as f32.
/// Division is correctly rounded and monotone in [0,1]. An exact rational >=
/// comparison is safe; distinct rationals farther apart than 2^-24 cannot round
/// to the same f32 in [0,1]. Only a near tie needs the original divisions.
#[derive(Debug, Copy, Clone)]
struct Schedule {
    total_a: usize, total_b: usize, rem_a: usize, rem_b: usize,
    balance: i64, near_tie: u64,
}
impl Schedule {
    #[inline]
    fn new(a: usize,b: usize) -> Self {
        Self { total_a:a, total_b:b, rem_a:a, rem_b:b, balance:0,
            near_tie:(a as u64*b as u64)>>24 }
    }
    #[inline]
    fn pending(&self) -> bool { self.rem_a > 0 && self.rem_b > 0 }
    #[inline]
    fn choose_a(&self) -> bool {
        self.balance >= 0 || (self.balance.unsigned_abs() <= self.near_tie
             && ratio(self.rem_a,self.total_a) >= ratio(self.rem_b,self.total_b))
    }
    #[inline]
    fn take_a(&mut self) { self.rem_a-=1; self.balance-=self.total_b as i64; }
    #[inline]
    fn take_b(&mut self) { self.rem_b-=1; self.balance+=self.total_a as i64; }
}

/// Frequent native-endian unchanged-channel downsampling avoids the generic
/// remix branches entirely. Frame width is a compile-time constant.
fn downsample_passthrough<const C:usize>(input:&[i16], output:&mut [i16], p:Plan) -> Option<usize> {
    let mut schedule=Schedule::new(p.out_frames,p.frames.checked_sub(p.out_frames)?);
    let mut source=0;
    let mut written=0;
    while schedule.pending() {
        if schedule.choose_a() {
            output[written*C..(written+1)*C].copy_from_slice(&input[source*C..(source+1)*C]);
            written+=1;
            schedule.take_a();
        } else { schedule.take_b(); }
        source+=1;
    }
    Some(written*C)
}

pub fn convert(input: &[i16], swap: bool, input_rate: u32, ic: usize,
               output: &mut [i16], output_rate: u32, oc: usize) -> Option<usize> {
    let p = plan(input.len(), input_rate, ic, output_rate, oc)?;
    if output.len() != p.output_capacity { return None; }
    if input_rate == output_rate {
        if ic == oc && !swap { output[..p.remix_shorts].copy_from_slice(input); }
        else { for i in 0..p.frames { frame(input, i, ic, oc, swap, output, i); } }
        return Some(p.remix_shorts);
    }
    if input_rate > output_rate {
        if ic==oc && !swap {
            return if ic==1 { downsample_passthrough::<1>(input,output,p) }
                else { downsample_passthrough::<2>(input,output,p) };
        }
        let mut schedule=Schedule::new(p.out_frames,p.frames.checked_sub(p.out_frames)?);
        let mut written = 0;
        let mut source = 0;
        // Match legacy: stop when *either* remaining count becomes zero.
        // Do not opportunistically drain the last samples (would change output).
        while schedule.pending() {
            if schedule.choose_a() {
                frame(input, source, ic, oc, swap, output, written);
                written += 1;
                schedule.take_a();
            } else { schedule.take_b(); }
            source += 1;
        }
        return Some(written * oc);
    }
    let mut schedule=Schedule::new(p.frames,p.out_frames.checked_sub(p.frames)?);
    let mut source = 0;
    let mut written = 0;
    while schedule.pending() {
        if schedule.choose_a() {
            frame(input, source, ic, oc, swap, output, written);
            source += 1;
            schedule.take_a();
        } else {
            // First iteration chooses the source (1 >= 1). Mono and stereo
            // Java fakeSample addresses resolve exactly to the previous frame.
            debug_assert!(written > 0);
            let prev = (written - 1) * oc;
            let dst = written * oc;
            output[dst] = output[prev];
            if oc == 2 { output[dst + 1] = output[prev + 1]; }
            schedule.take_b();
        }
        written += 1;
    }
    Some(written * oc)
}

/// Isolated candidate C ABI. Reject before creating slices; C JNI also checks capacity.
/// No aliasing; input/output are borrowed for this invocation only.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_pcm_convert_v1(input: *const i16, input_len: usize, swap: u8,
    input_rate: u32, ic: u32, output: *mut i16, output_len: usize, output_rate: u32, oc: u32) -> i32 {
    if input.is_null() || output.is_null() || (input as usize) % 2 != 0 || (output as usize) % 2 != 0 || swap > 1 { return -1; }
    let Some(p) = plan(input_len, input_rate, ic as usize, output_rate, oc as usize) else { return -1; };
    if p.output_capacity != output_len { return -1; }
    let Some(input_end) = (input as usize).checked_add(input_len * 2) else { return -1; };
    let Some(output_end) = (output as usize).checked_add(output_len * 2) else { return -1; };
    if (input as usize) < output_end && (output as usize) < input_end { return -1; }
    let input = unsafe { std::slice::from_raw_parts(input, input_len) };
    let output = unsafe { std::slice::from_raw_parts_mut(output, output_len) };
    convert(input, swap != 0, input_rate, ic as usize, output, output_rate, oc as usize).map_or(-1, |n| n as i32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn direct_fused_outputs_and_legacy_short_frame_truncation() {
        let input = [-32768, -32768, 1, 2, 32767, 32767];
        let mut out = [123; 13];
        assert_eq!(convert(&input, false, 48_000, 2, &mut out, 48_000, 1), Some(3));
        // The loudest positive pair wraps exactly as the original
        // Java signed-int multiplication and narrowing short cast do.
        assert_eq!(&out[..3], &[-32768, 4, -32768]);
        assert!(out[3..].iter().all(|&x| x == 123));
        let mut too_short_for_drop = [123; 11];
        // Input one frame rounds back to one output frame, and legacy
        // downsampler's drop loop therefore returns without writing.
        assert_eq!(convert(&[5], false, 48_000, 1, &mut too_short_for_drop, 44_100, 1), Some(0));
        assert!(too_short_for_drop.iter().all(|&x| x == 123));
    }

    fn ratio_ge(a:usize,a_total:usize,b:usize,b_total:usize)->bool {
        let mut schedule=Schedule::new(a_total,b_total);
        schedule.rem_a=a; schedule.rem_b=b;
        schedule.balance=a as i64*b_total as i64-b as i64*a_total as i64;
        schedule.choose_a()
    }

    #[test]
    fn bounded_fraction_comparison_matches_f32_including_near_ties() {
        for a_total in 1..=32 {
            for b_total in 1..=32 {
                for a in 1..=a_total {
                    for b in 1..=b_total {
                        assert_eq!(ratio_ge(a,a_total,b,b_total), ratio(a,a_total)>=ratio(b,b_total));
                    }
                }
            }
        }
        let mut seed = 0x2fd7e913u32;
        let mut random = || { seed ^= seed << 13; seed ^= seed >> 17; seed ^= seed << 5; seed as usize };
        for _ in 0..1_000_000 {
            let a_total=1+random()%MAX_SHORTS;
            let b_total=1+random()%MAX_SHORTS;
            let a=1+random()%a_total;
            // Check generic fractions and the closest integer ratios around
            // equality, where distinct exact rationals can round to one f32.
            let b=1+random()%b_total;
            assert_eq!(ratio_ge(a,a_total,b,b_total), ratio(a,a_total)>=ratio(b,b_total));
            let close=(a as u64 * b_total as u64 / a_total as u64) as usize;
            for b in close.saturating_sub(1).max(1)..=(close+1).min(b_total) {
                assert_eq!(ratio_ge(a,a_total,b,b_total), ratio(a,a_total)>=ratio(b,b_total),
                    "{a}/{a_total} versus {b}/{b_total}");
            }
        }
    }

    #[test]
    fn incremental_schedule_matches_direct_java_ratios() {
        for total_a in 1..=128 {
            for total_b in 1..=128 {
                let mut schedule=Schedule::new(total_a,total_b);
                while schedule.pending() {
                    assert_eq!(schedule.balance,schedule.rem_a as i64*total_b as i64-
                        schedule.rem_b as i64*total_a as i64);
                    let want=ratio(schedule.rem_a,total_a)>=ratio(schedule.rem_b,total_b);
                    assert_eq!(schedule.choose_a(),want);
                    if want { schedule.take_a(); } else { schedule.take_b(); }
                }
            }
        }
    }

    #[test]
    fn rejects_before_mutating_output() {
        let input = [7, 9, 11, 13];
        let mut out = [14; 12];
        assert_eq!(convert(&input[..3], false, 48_000, 2, &mut out, 48_000, 1), None);
        assert_eq!(convert(&input, false, 0, 2, &mut out, 48_000, 1), None);
        assert_eq!(convert(&input, false, 48_000, 2, &mut out[..11], 48_000, 1), None);
        assert_eq!(out, [14; 12]);
        assert_eq!(unsafe { yumi_core_pcm_convert_v1(input.as_ptr(), 4, 0, 48_000, 2,
            std::ptr::null_mut(), 12, 48_000, 1) }, -1);
    }
}
