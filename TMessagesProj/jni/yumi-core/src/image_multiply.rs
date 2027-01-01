//! Exact local RGBA scale using a caller-verified fixed-point lookup table.
//! C++ validates all 256 legacy float LUT outputs before selecting this path.
const MAX_PIXELS: usize = 4096 * 4096;
const ONE: u32 = 65536;
#[inline]
fn scale(v:u8,multiplier:u32)->u8 {
    ((u32::from(v)*multiplier+32768)>>16) as u8
}
#[cfg(target_arch="aarch64")]
fn neon_blocks(src:&[u8],dst:&mut[u8],m:u32)->usize{
    use std::arch::aarch64::*;
    let n=dst.len()/16*16;
    for i in (0..n).step_by(16){
        unsafe{
            let alpha=vreinterpretq_u8_u32(vdupq_n_u32(0xff000000));
            let value=if m==0{vdupq_n_u8(0)}else{
                let v=vld1q_u8(src.as_ptr().add(i));
                if m==ONE{v}else{
                    let lo=vmovl_u8(vget_low_u8(v));let hi=vmovl_u8(vget_high_u8(v));
                    let n=m as u16;
                    let l0=vrshrn_n_u32::<16>(vmull_n_u16(vget_low_u16(lo),n));
                    let l1=vrshrn_n_u32::<16>(vmull_n_u16(vget_high_u16(lo),n));
                    let h0=vrshrn_n_u32::<16>(vmull_n_u16(vget_low_u16(hi),n));
                    let h1=vrshrn_n_u32::<16>(vmull_n_u16(vget_high_u16(hi),n));
                    vcombine_u8(vmovn_u16(vcombine_u16(l0,l1)),vmovn_u16(vcombine_u16(h0,h1)))
                }
            };
            vst1q_u8(dst.as_mut_ptr().add(i),vorrq_u8(value,alpha));
        }
    }
    n
}
#[cfg(any(target_arch="x86",target_arch="x86_64"))]
#[target_feature(enable="avx2")]
unsafe fn avx2_blocks(src:&[u8],dst:&mut[u8],m:u32)->usize{
    #[cfg(target_arch="x86")] use std::arch::x86::*;
    #[cfg(target_arch="x86_64")] use std::arch::x86_64::*;
    let n=dst.len()/32*32;
    let alpha=_mm256_set1_epi32(0xff000000u32 as i32);
    let mul=_mm256_set1_epi16(m as i16);
    for i in (0..n).step_by(32){
        unsafe{
            let value=if m==0{_mm256_setzero_si256()}else{
                let v=_mm256_loadu_si256(src.as_ptr().add(i).cast());
                if m==ONE{v}else{
                    let lo=_mm256_cvtepu8_epi16(_mm256_castsi256_si128(v));
                    let hi=_mm256_cvtepu8_epi16(_mm256_extracti128_si256::<1>(v));
                    // high 16 product bits + the rounding bit of low half
                    let lo=_mm256_add_epi16(_mm256_mulhi_epu16(lo,mul),
                        _mm256_srli_epi16::<15>(_mm256_mullo_epi16(lo,mul)));
                    let hi=_mm256_add_epi16(_mm256_mulhi_epu16(hi,mul),
                        _mm256_srli_epi16::<15>(_mm256_mullo_epi16(hi,mul)));
                    _mm256_permute4x64_epi64::<0xd8>(_mm256_packus_epi16(lo,hi))
                }
            };
            _mm256_storeu_si256(dst.as_mut_ptr().add(i).cast(),_mm256_or_si256(value,alpha));
        }
    }
    n
}
fn backend()->Option<bool>{
    #[cfg(target_arch="aarch64")] {Some(false)}
    #[cfg(any(target_arch="x86",target_arch="x86_64"))]
    {std::arch::is_x86_feature_detected!("avx2").then_some(true)}
    #[cfg(not(any(target_arch="aarch64",target_arch="x86",target_arch="x86_64")))] {None}
}
fn row(src:&[u8],dst:&mut[u8],m:u32,avx2:bool){
    #[cfg(target_arch="aarch64")]
    let done=neon_blocks(src,dst,m);
    #[cfg(any(target_arch="x86",target_arch="x86_64"))]
    let done=if avx2{unsafe{avx2_blocks(src,dst,m)}}else{0};
    #[cfg(not(any(target_arch="aarch64",target_arch="x86",target_arch="x86_64")))]
    let done=0usize;
    let _=avx2;
    for (s,d) in src[done..].chunks_exact(4).zip(dst[done..].chunks_exact_mut(4)){
        d.copy_from_slice(&[scale(s[0],m),scale(s[1],m),scale(s[2],m),255]);
    }
}
fn span(row:usize,h:usize,stride:usize)->Option<usize>{
    h.checked_sub(1)?.checked_mul(stride)?.checked_add(row)
}

/// Caller has verified (i*multiplier+32768)>>16 equals legacy LUT[i]
/// for all i in 0..255. Return -1 before writes on unsupported CPU or
/// malformed geometry, length, range, overlap, multiplier.
///
/// # Safety
/// Caller provides live disjoint source/destination and excludes concurrent
/// mutation. No access exceeds the exact strided spans.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_rgba_multiply_v1(
    src:*const u8,src_len:usize,dst:*mut u8,dst_len:usize,w:u32,h:u32,
    si:usize,so:usize,multiplier:u32,
)->i32{
    let(w,h)=(w as usize,h as usize);
    let Some(count)=w.checked_mul(h)else{return -1;};
    let Some(row_bytes)=w.checked_mul(4)else{return -1;};
    if count==0||count>MAX_PIXELS||multiplier>ONE||src.is_null()||dst.is_null()
        ||src_len>isize::MAX as usize||dst_len>isize::MAX as usize||si<row_bytes||so<row_bytes
        ||span(row_bytes,h,si)!=Some(src_len)||span(row_bytes,h,so)!=Some(dst_len){return -1;}
    let sp=src.addr();let dp=dst.addr();
    let Some(se)=sp.checked_add(src_len)else{return -1;};
    let Some(de)=dp.checked_add(dst_len)else{return -1;};
    if sp<de&&dp<se{return -1;}
    let Some(avx2)=backend()else{return -1;};
    let src=unsafe{std::slice::from_raw_parts(src,src_len)};
    let dst=unsafe{std::slice::from_raw_parts_mut(dst,dst_len)};
    if si==row_bytes&&so==row_bytes {row(src,dst,multiplier,avx2);}
    else{for y in 0..h{row(&src[y*si..y*si+row_bytes],&mut dst[y*so..y*so+row_bytes],multiplier,avx2);}}
    0
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn vector_tail_and_extreme_multiplier(){
        let Some(_) = backend() else{return;};
        for w in [1usize,3,4,7,8,9,15,16,17,32,33,256,257]{
            for n in [0,1,32768,45678,65535,65536]{
                let mut src=vec![33u8;w*4];let mut dst=vec![0x9fu8;w*4];
                for(i,x)in src.iter_mut().enumerate(){*x=(i as u8).wrapping_mul(73);}
                assert_eq!(unsafe{yumi_core_rgba_multiply_v1(src.as_ptr(),src.len(),dst.as_mut_ptr(),dst.len(),w as u32,1,w*4,w*4,n)},0);
                for(i,x)in dst.iter().enumerate(){assert_eq!(*x,if i%4==3{255}else{scale(src[i],n)});}
            }
        }
    }
    #[test]
    fn invalid_untouched(){
        let src=[44u8;16];let mut dst=[99u8;16];
        assert_eq!(unsafe{yumi_core_rgba_multiply_v1(src.as_ptr(),16,dst.as_mut_ptr(),16,2,2,8,8,65537)},-1);
        assert_eq!(dst,[99;16]);
        assert_eq!(unsafe{yumi_core_rgba_multiply_v1(src.as_ptr(),15,dst.as_mut_ptr(),16,2,2,8,8,32000)},-1);
        assert_eq!(dst,[99;16]);
    }
}
