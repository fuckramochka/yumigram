//! Bounded local RGBA to alpha-only raster conversion for animation caches.
//! No Java or AndroidBitmap ownership crosses the native boundary.
const MAX_PIXELS: usize = 4096 * 4096;

#[cfg(target_arch = "aarch64")]
#[inline]
fn extract_blocks(rgba: &[u8], alpha: &mut [u8], _: bool) -> usize {
    use std::arch::aarch64::{vld4q_u8, vst1q_u8};
    let n=alpha.len()/16*16;
    for i in (0..n).step_by(16) {
        // Each 64-byte deinterleaving load is within rgba's 4*n bytes;
        // the fourth vector is the alpha channel, stored without padding.
        unsafe {
            let lanes=vld4q_u8(rgba.as_ptr().add(i*4));
            vst1q_u8(alpha.as_mut_ptr().add(i),lanes.3);
        }
    }
    n
}

#[cfg(any(target_arch = "x86", target_arch = "x86_64"))]
#[target_feature(enable="avx2")]
unsafe fn extract_avx2(rgba: &[u8], alpha: &mut [u8]) -> usize {
    #[cfg(target_arch="x86")]
    use std::arch::x86::*;
    #[cfg(target_arch="x86_64")]
    use std::arch::x86_64::*;
    let n=alpha.len()/32*32;
    let reorder=_mm256_setr_epi32(0,4,1,5,2,6,3,7);
    for i in (0..n).step_by(32) {
        // Four unaligned 32-byte loads read exactly 32 RGBA pixels.
        // AVX2 pack operations are lane-local; reorder the 4-byte groups.
        unsafe {
            let p=rgba.as_ptr().add(i*4).cast::<__m256i>();
            let a=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p));
            let b=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p.add(1)));
            let c=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p.add(2)));
            let d=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p.add(3)));
            let ab=_mm256_packs_epi32(a,b);
            let cd=_mm256_packs_epi32(c,d);
            let packed=_mm256_packus_epi16(ab,cd);
            _mm256_storeu_si256(alpha.as_mut_ptr().add(i).cast(),_mm256_permutevar8x32_epi32(packed,reorder));
        }
    }
    n
}

#[cfg(any(target_arch = "x86", target_arch = "x86_64"))]
#[inline]
fn extract_blocks(rgba: &[u8],alpha: &mut [u8],avx2: bool) -> usize {
    if avx2 { unsafe { extract_avx2(rgba,alpha) } } else {0}
}
#[cfg(not(any(target_arch = "aarch64", target_arch = "x86", target_arch = "x86_64")))]
#[inline]
fn extract_blocks(_: &[u8], _: &mut [u8], _: bool) -> usize {0}

#[inline]
fn extract_row(rgba: &[u8], alpha: &mut [u8], avx2: bool) {
    let consumed=extract_blocks(rgba,alpha,avx2);
    for (dst,pixel) in alpha[consumed..].iter_mut().zip(rgba[consumed*4..].chunks_exact(4)) {
        *dst = pixel[3];
    }
}

fn fast_backend() -> Option<bool> {
    #[cfg(any(target_arch = "x86", target_arch = "x86_64"))]
    {std::arch::is_x86_feature_detected!("avx2").then_some(true)}
    #[cfg(target_arch = "aarch64")]
    {Some(false)}
    #[cfg(not(any(target_arch = "aarch64", target_arch = "x86", target_arch = "x86_64")))]
    {None}
}

fn extract(rgba: &[u8], alpha: &mut [u8], width: usize, height: usize,
           src_stride: usize, dst_stride: usize, avx2: bool) {
    let row_bytes=width*4;
    if src_stride==row_bytes && dst_stride==width {
        extract_row(rgba,alpha,avx2);
    } else {
        for y in 0..height {
            let src=y*src_stride;
            let dst=y*dst_stride;
            extract_row(&rgba[src..src+row_bytes], &mut alpha[dst..dst+width],avx2);
        }
    }
}

fn required(row: usize, height: usize, stride: usize) -> Option<usize> {
    height.checked_sub(1)?.checked_mul(stride)?.checked_add(row)
}

/// Exact alpha-byte extraction, respecting both row strides. Return -1
/// without modifying destination for malformed lengths, geometry or overlap.
///
/// # Safety
/// Source and destination must describe live disjoint byte ranges; caller
/// owns the bitmap lock and must exclude concurrent modification.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_extract_alpha_v1(
    rgba: *const u8, rgba_len: usize, alpha: *mut u8, alpha_len: usize,
    width: u32, height: u32, src_stride: usize, dst_stride: usize,
) -> i32 {
    let (w,h)=(width as usize,height as usize);
    let Some(count)=w.checked_mul(h) else {return -1;};
    let Some(row)=w.checked_mul(4) else {return -1;};
    if count==0 || count>MAX_PIXELS || src_stride<row || dst_stride<w ||
        rgba.is_null() || alpha.is_null() || rgba_len>isize::MAX as usize ||
        alpha_len>isize::MAX as usize ||
        required(row,h,src_stride)!=Some(rgba_len) ||
        required(w,h,dst_stride)!=Some(alpha_len) {
        return -1;
    }
    let src=rgba.addr(); let dst=alpha.addr();
    let Some(src_end)=src.checked_add(rgba_len) else{return -1;};
    let Some(dst_end)=dst.checked_add(alpha_len) else{return -1;};
    if src<dst_end && dst<src_end {return -1;}
    // Keep C++ as the fallback on CPU targets without a demonstrated fast
    // backend. In particular, do not require Neon on legacy ARMv7 or AVX2
    // on older x86 devices.
    let Some(avx2)=fast_backend() else{return -1;};
    let rgba=unsafe{std::slice::from_raw_parts(rgba,rgba_len)};
    let alpha=unsafe{std::slice::from_raw_parts_mut(alpha,alpha_len)};
    extract(rgba,alpha,w,h,src_stride,dst_stride,avx2);
    0
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn exact_alpha_with_padding(){
        let input=[1,2,3,4,5,6,7,8,9,9,9,9,11,12,13,14,15,16,17,18];
        let mut dest=[77u8;5];
        if fast_backend().is_some(){
            assert_eq!(unsafe{yumi_core_extract_alpha_v1(input.as_ptr(),input.len(),dest.as_mut_ptr(),
                dest.len(),2,2,12,3)},0);
        }else{
            assert_eq!(unsafe{yumi_core_extract_alpha_v1(input.as_ptr(),input.len(),dest.as_mut_ptr(),
                dest.len(),2,2,12,3)},-1);
            assert_eq!(dest,[77;5]);
            extract(&input,&mut dest,2,2,12,3,false);
        }
        assert_eq!(dest,[4,8,77,14,18]);
    }
    #[test]
    fn vector_blocks_and_tails(){
        for n in 1..260 {
            let mut src=vec![0u8;n*4];let mut out=vec![0u8;n];
            for (i,px) in src.chunks_exact_mut(4).enumerate(){
                px.copy_from_slice(&[0x12,0x34,0x56,(i as u8).wrapping_mul(37)]);
            }
            if fast_backend().is_some(){
                assert_eq!(unsafe{yumi_core_extract_alpha_v1(src.as_ptr(),src.len(),out.as_mut_ptr(),
                    out.len(),n as u32,1,n*4,n)},0);
            }else{
                extract(&src,&mut out,n,1,n*4,n,false);
            }
            for(i,b)in out.iter().enumerate(){assert_eq!(*b,(i as u8).wrapping_mul(37));}
        }
    }
    #[test]
    fn invalid_input_no_mutation(){
        let mut data=[1u8;32];
        let old=data;
        assert_eq!(unsafe{yumi_core_extract_alpha_v1(data.as_ptr(),16,data.as_mut_ptr(),4,2,2,8,2)},-1);
        assert_eq!(data,old);
        let input=[2u8;16];let mut out=[7u8;4];
        assert_eq!(unsafe{yumi_core_extract_alpha_v1(input.as_ptr(),15,out.as_mut_ptr(),4,2,2,8,2)},-1);
        assert_eq!(out,[7;4]);
    }
}
