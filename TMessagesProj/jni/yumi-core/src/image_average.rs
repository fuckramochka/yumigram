//! Exact per-channel RGBA sums for a bounded rectangular bitmap region.
//! AndroidBitmap acquisition and the JNI final color packing stay in C++.
const MAX_PIXELS: usize = 4096 * 4096;

#[repr(C)]
#[derive(Clone, Copy, Default, Debug, PartialEq, Eq)]
pub struct RgbaSums {
    pub red: u32,
    pub green: u32,
    pub blue: u32,
    pub alpha: u32,
}

#[inline]
fn accumulate_row(pixels: &[u8], sums: &mut RgbaSums) {
    let mut r = 0u32;
    let mut g = 0u32;
    let mut b = 0u32;
    let mut a = 0u32;
    for px in pixels.chunks_exact(4) {
        r += u32::from(px[0]);
        g += u32::from(px[1]);
        b += u32::from(px[2]);
        a += u32::from(px[3]);
    }
    sums.red += r;
    sums.green += g;
    sums.blue += b;
    sums.alpha += a;
}

fn accumulate(pixels: &[u8], row_bytes: usize, stride: usize, height: usize) -> RgbaSums {
    let mut sums = RgbaSums::default();
    if row_bytes == stride {
        // Flatten the whole ROI when there is no row gap/padding, so LLVM
        // can reduce one contiguous batch without repeated row tails.
        accumulate_row(pixels, &mut sums);
    } else {
        for y in 0..height {
            let offset = y * stride;
            accumulate_row(&pixels[offset..offset + row_bytes], &mut sums);
        }
    }
    sums
}

/// Return 0 for exact u32 channel sums or -1 without output mutation.
/// 16,777,216 pixels * 255 <= u32::MAX; callers can retain a u64 fallback.
///
/// # Safety
/// Pixels is the live read-only rectangular region beginning at its first
/// RGBA pixel, with the described row strides. Output is aligned, writable
/// and disjoint from the provided region, and neither is concurrently mutated.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_rgba_region_sums_v1(
    pixels: *const u8,
    input_len: usize,
    width: u32,
    height: u32,
    stride: usize,
    out: *mut RgbaSums,
) -> i32 {
    let Some(count) = (width as usize).checked_mul(height as usize) else { return -1; };
    let Some(row_bytes) = (width as usize).checked_mul(4) else { return -1; };
    if count == 0 || count > MAX_PIXELS || stride < row_bytes ||
        pixels.is_null() || out.is_null() || !out.is_aligned() {
        return -1;
    }
    let Some(required) = (height as usize - 1).checked_mul(stride)
        .and_then(|v| v.checked_add(row_bytes)) else { return -1; };
    if required != input_len || input_len > isize::MAX as usize {
        return -1;
    }
    let src = pixels.addr();
    let dst = out.addr();
    let Some(src_end) = src.checked_add(input_len) else { return -1; };
    let Some(dst_end) = dst.checked_add(std::mem::size_of::<RgbaSums>()) else { return -1; };
    if src < dst_end && dst < src_end {
        return -1;
    }
    let pixels = unsafe { std::slice::from_raw_parts(pixels, input_len) };
    let sums = accumulate(pixels, row_bytes, stride, height as usize);
    unsafe { out.write(sums) };
    0
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn contiguous_and_strided_extrema(){
        let pixels=[255,2,7,0, 3,4,255,255, 88,88,88,88, 250,6,0,100, 0,9,8,2];
        let mut out=RgbaSums::default();
        assert_eq!(unsafe{yumi_core_rgba_region_sums_v1(pixels.as_ptr(),20,2,2,12,&mut out)},0);
        assert_eq!(out,RgbaSums{red:508,green:21,blue:270,alpha:357});
        assert_eq!(unsafe{yumi_core_rgba_region_sums_v1(pixels.as_ptr(),8,2,1,8,&mut out)},0);
        assert_eq!(out,RgbaSums{red:258,green:6,blue:262,alpha:255});
    }
    #[test]
    fn rejected_input_untouched(){
        let pixels=[0u8;16];
        let mut out=RgbaSums{red:1,green:2,blue:3,alpha:4};
        let expected=out;
        for (len,w,h,stride) in [(8,2,2,8),(16,2,2,7),(16,0,2,8),(16,u32::MAX,u32::MAX,usize::MAX)]{
            assert_eq!(unsafe{yumi_core_rgba_region_sums_v1(pixels.as_ptr(),len,w,h,stride,&mut out)},-1);
            assert_eq!(out,expected);
        }
    }
}
