//! Bounded RGBA scan with exact decision bounds for Utilities.needInvert.
//! Bitmap locking and the legacy final floating comparison stay in C++.
const MAX_PIXELS: usize = 150 * 150;

#[repr(C)]
#[derive(Clone, Copy, Default, Debug, PartialEq, Eq)]
pub struct ImageInvertStats {
    pub has_alpha: u32,
    pub matching: u32,
    pub ambiguous: u32,
    pub total: u32,
}

/// For each non-transparent pixel, legacy C++ scales RGB by alpha/255,
/// truncates each channel to u8, then tests brightness < .25 and
/// saturation < .1. Scaling is monotone, so only extrema are needed.
/// The integer expressions are exhaustively checked against C++ with
/// production fast-math flags for all alpha/extrema combinations in scalar
/// and vectorized batches. The ambiguous count bounds float division at
/// strictly-equal saturation; C++ retains the final decision and fallback.
#[inline]
fn scale255(x: u16) -> u16 {
    // For x in 0..=255*255, this is exactly floor(x / 255).
    (x + 1 + (x >> 8)) >> 8
}

pub fn image_invert_stats(rgba: &[u8]) -> ImageInvertStats {
    let mut result = ImageInvertStats::default();
    for pix in rgba.chunks_exact(4) {
        let a = u16::from(pix[3]);
        result.has_alpha |= u32::from(a != 255);
        let visible = a != 0;
        result.total += u32::from(visible);
        let max = scale255(u16::from(pix[0].max(pix[1]).max(pix[2])) * a);
        let min = scale255(u16::from(pix[0].min(pix[1]).min(pix[2])) * a);
        let delta10 = (max - min) * 10;
        let dark = visible & (max < 64);
        result.matching += u32::from(dark & ((max == 0) | (delta10 < max)));
        // Fast-math C++ vector division can round exact 0.1 saturation to
        // either side of its strict threshold. Bound these pixels.
        result.ambiguous += u32::from(dark & (max != 0) & (delta10 == max));
    }
    result
}

/// Caller's RGBA block and writable output stats are live and non-overlapping.
/// On rejection, leave the destination unmodified. No heap allocation and no
/// JNI reference/bitmap ownership crosses this boundary.
///
/// # Safety
/// The input must point to pixel_count * 4 readable bytes and out to one
/// aligned writable ImageInvertStats, disjoint from the input.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_image_invert_stats_v1(
    rgba: *const u8,
    pixel_count: usize,
    out: *mut ImageInvertStats,
) -> i32 {
    if rgba.is_null() || out.is_null() || !out.is_aligned()
        || !(1..=MAX_PIXELS).contains(&pixel_count) {
        return -1;
    }
    let length = pixel_count * 4;
    let src = rgba.addr();
    let dst = out.addr();
    let Some(src_end) = src.checked_add(length) else { return -1; };
    let Some(dst_end) = dst.checked_add(std::mem::size_of::<ImageInvertStats>()) else { return -1; };
    if src < dst_end && dst < src_end {
        return -1;
    }
    let stats = image_invert_stats(unsafe { std::slice::from_raw_parts(rgba, length) });
    unsafe { out.write(stats) };
    0
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn integer_scale_is_exact_255_division() {
        for x in 0..=65025u16 {
            assert_eq!(scale255(x),x/255);
        }
    }
    #[test]
    fn alpha_extrema_and_strict_thresholds() {
        // A zero-alpha pixel is ignored regardless of its RGB.
        let pix = [255,255,255,0, 63,63,63,255, 64,64,64,255,
                   10,9,10,255, 11,10,11,255, 255,0,0,1, 0,0,0,1];
        assert_eq!(image_invert_stats(&pix),ImageInvertStats{has_alpha:1,matching:3,ambiguous:1,total:6});
    }
    #[test]
    fn no_mutation_on_rejection() {
        let mut out=ImageInvertStats{has_alpha:11,matching:22,ambiguous:44,total:33};
        let old=out;
        let rgba=[1u8;4];
        for (ptr,len) in [(rgba.as_ptr(),0),(rgba.as_ptr(),MAX_PIXELS+1),(std::ptr::null(),1)] {
            assert_eq!(unsafe{yumi_core_image_invert_stats_v1(ptr,len,&mut out)},-1);
            assert_eq!(out,old);
        }
        let mut words=[0u32;4];
        let ptr=words.as_mut_ptr().cast::<u8>();
        let dst=words.as_mut_ptr().cast::<ImageInvertStats>();
        assert_eq!(unsafe{yumi_core_image_invert_stats_v1(ptr,4,dst)},-1);
        assert_eq!(words,[0;4]);
    }
}
