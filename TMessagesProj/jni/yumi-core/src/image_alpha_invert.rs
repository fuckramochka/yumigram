//! Exact local alpha inversion for the dark-wallpaper mask conversion.
//! For valid intensity 0..255: alpha_out = 255 - floor(alpha_in*intensity/255).
//! RGBA output always uses black RGB; ALPHA_8 output contains just alpha.
const MAX_PIXELS: usize = 4096 * 4096;

#[inline]
fn inverted(a: u8, intensity: u16) -> u8 {
    let p = u16::from(a) * intensity;
    (255 - ((p + 1 + (p >> 8)) >> 8)) as u8
}

#[cfg(target_arch = "aarch64")]
#[inline]
fn neon_blocks<const SRC_RGBA: bool,const DST_RGBA:bool>(src:&[u8],dst:&mut[u8],intensity:u16)->usize{
    use std::arch::aarch64::*;
    let n=dst.len()/(if DST_RGBA{4}else{1})/16*16;
    for i in (0..n).step_by(16) {
        // Each full vector load/store is contained within its validated row.
        unsafe {
            let a=if SRC_RGBA {vld4q_u8(src.as_ptr().add(i*4)).3} else {vld1q_u8(src.as_ptr().add(i))};
            let value=if intensity==255 {vmvnq_u8(a)} else if intensity==0 {vdupq_n_u8(255)} else {
                let lo=vmulq_n_u16(vmovl_u8(vget_low_u8(a)),intensity);
                let hi=vmulq_n_u16(vmovl_u8(vget_high_u8(a)),intensity);
                let one=vdupq_n_u16(1);
                let lo=vshrq_n_u16::<8>(vaddq_u16(vaddq_u16(lo,one),vshrq_n_u16::<8>(lo)));
                let hi=vshrq_n_u16::<8>(vaddq_u16(vaddq_u16(hi,one),vshrq_n_u16::<8>(hi)));
                vsubq_u8(vdupq_n_u8(255),vcombine_u8(vmovn_u16(lo),vmovn_u16(hi)))
            };
            if DST_RGBA {
                let z=vdupq_n_u8(0);
                vst4q_u8(dst.as_mut_ptr().add(i*4),uint8x16x4_t(z,z,z,value));
            }else{vst1q_u8(dst.as_mut_ptr().add(i),value);}
        }
    }
    n
}

#[cfg(any(target_arch = "x86", target_arch = "x86_64"))]
#[target_feature(enable="avx2")]
unsafe fn avx2_blocks<const SRC_RGBA:bool,const DST_RGBA:bool>(src:&[u8],dst:&mut[u8],intensity:u16)->usize{
    #[cfg(target_arch="x86")] use std::arch::x86::*;
    #[cfg(target_arch="x86_64")] use std::arch::x86_64::*;
    let n=dst.len()/(if DST_RGBA{4}else{1})/32*32;
    let reorder=_mm256_setr_epi32(0,4,1,5,2,6,3,7);
    let white=_mm256_set1_epi8(-1);
    let one=_mm256_set1_epi16(1);
    let mul=_mm256_set1_epi16(intensity as i16);
    for i in (0..n).step_by(32) {
        unsafe {
            let a=if SRC_RGBA {
                let p=src.as_ptr().add(i*4).cast::<__m256i>();
                let a=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p));
                let b=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p.add(1)));
                let c=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p.add(2)));
                let d=_mm256_srli_epi32::<24>(_mm256_loadu_si256(p.add(3)));
                _mm256_permutevar8x32_epi32(_mm256_packus_epi16(
                    _mm256_packs_epi32(a,b),_mm256_packs_epi32(c,d)),reorder)
            }else{_mm256_loadu_si256(src.as_ptr().add(i).cast())};
            let value=if intensity==255 {_mm256_xor_si256(a,white)} else if intensity==0 {white} else {
                let lo=_mm256_mullo_epi16(_mm256_cvtepu8_epi16(_mm256_castsi256_si128(a)),mul);
                let hi=_mm256_mullo_epi16(_mm256_cvtepu8_epi16(_mm256_extracti128_si256::<1>(a)),mul);
                let lo=_mm256_srli_epi16::<8>(_mm256_add_epi16(_mm256_add_epi16(lo,one),_mm256_srli_epi16::<8>(lo)));
                let hi=_mm256_srli_epi16::<8>(_mm256_add_epi16(_mm256_add_epi16(hi,one),_mm256_srli_epi16::<8>(hi)));
                // AVX2 pack is lane-local; reorder contiguous 8-byte groups.
                _mm256_sub_epi8(white,_mm256_permute4x64_epi64::<0xd8>(_mm256_packus_epi16(lo,hi)))
            };
            if DST_RGBA {
                let lo=_mm256_castsi256_si128(value);let hi=_mm256_extracti128_si256::<1>(value);
                let p=dst.as_mut_ptr().add(i*4).cast::<__m256i>();
                _mm256_storeu_si256(p,_mm256_slli_epi32::<24>(_mm256_cvtepu8_epi32(lo)));
                _mm256_storeu_si256(p.add(1),_mm256_slli_epi32::<24>(_mm256_cvtepu8_epi32(_mm_srli_si128::<8>(lo))));
                _mm256_storeu_si256(p.add(2),_mm256_slli_epi32::<24>(_mm256_cvtepu8_epi32(hi)));
                _mm256_storeu_si256(p.add(3),_mm256_slli_epi32::<24>(_mm256_cvtepu8_epi32(_mm_srli_si128::<8>(hi))));
            }else{_mm256_storeu_si256(dst.as_mut_ptr().add(i).cast(),value);}
        }
    }
    n
}

fn backend() -> Option<bool>{
    #[cfg(target_arch="aarch64")] {Some(false)}
    #[cfg(any(target_arch="x86",target_arch="x86_64"))]
    {std::arch::is_x86_feature_detected!("avx2").then_some(true)}
    #[cfg(not(any(target_arch="aarch64",target_arch="x86",target_arch="x86_64")))] {None}
}

fn row<const SRC_RGBA:bool,const DST_RGBA:bool>(src:&[u8],dst:&mut[u8],intensity:u16,avx2:bool){
    #[cfg(target_arch="aarch64")]
    let consumed=neon_blocks::<SRC_RGBA,DST_RGBA>(src,dst,intensity);
    #[cfg(any(target_arch="x86",target_arch="x86_64"))]
    let consumed=if avx2{unsafe{avx2_blocks::<SRC_RGBA,DST_RGBA>(src,dst,intensity)}}else{0};
    #[cfg(not(any(target_arch="aarch64",target_arch="x86",target_arch="x86_64")))]
    let consumed=0usize;
    let _=avx2;
    let sb=if SRC_RGBA{4}else{1};
    let db=if DST_RGBA{4}else{1};
    for i in consumed..dst.len()/db {
        let alpha=src[i*sb+if SRC_RGBA{3}else{0}];
        let a=inverted(alpha,intensity);
        if DST_RGBA { dst[i*4..i*4+4].copy_from_slice(&[0,0,0,a]); }
        else {dst[i]=a;}
    }
}

fn convert<const SRC_RGBA:bool,const DST_RGBA:bool>(
    src:&[u8],dst:&mut[u8],w:usize,h:usize,si:usize,so:usize,intensity:u16,avx2:bool
){
    let sr=w*if SRC_RGBA{4}else{1};
    let dr=w*if DST_RGBA{4}else{1};
    if sr==si&&dr==so {row::<SRC_RGBA,DST_RGBA>(src,dst,intensity,avx2);}
    else{for y in 0..h{
        row::<SRC_RGBA,DST_RGBA>(&src[y*si..y*si+sr],&mut dst[y*so..y*so+dr],intensity,avx2);
    }}
}
fn span(row:usize, height:usize, stride:usize)->Option<usize>{
    (height.checked_sub(1)?).checked_mul(stride)?.checked_add(row)
}

/// Return -1 without destination mutation for unsupported CPU, invalid
/// bit format, intensity, geometry, overlap or pointer/length.
///
/// # Safety
/// Caller owns the live disjoint byte ranges and excludes concurrent access.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_alpha_invert_v1(
    src:*const u8,src_len:usize,dst:*mut u8,dst_len:usize,
    w:u32,h:u32,si:usize,so:usize,sb:u32,db:u32,intensity:u32,
)->i32{
    let(w,h)=(w as usize,h as usize);
    let Some(count)=w.checked_mul(h)else{return -1;};
    if count==0||count>MAX_PIXELS||!matches!(sb,1|4)||!matches!(db,1|4)||intensity>255
        ||src.is_null()||dst.is_null()||src_len>isize::MAX as usize||dst_len>isize::MAX as usize{return -1;}
    let Some(sr)=w.checked_mul(sb as usize)else{return -1;};
    let Some(dr)=w.checked_mul(db as usize)else{return -1;};
    if si<sr||so<dr||span(sr,h,si)!=Some(src_len)||span(dr,h,so)!=Some(dst_len){return -1;}
    let sp=src.addr();let dp=dst.addr();
    let Some(se)=sp.checked_add(src_len)else{return -1;};
    let Some(de)=dp.checked_add(dst_len)else{return -1;};
    if sp<de&&dp<se{return -1;}
    let Some(avx2)=backend()else{return -1;};
    let src=unsafe{std::slice::from_raw_parts(src,src_len)};
    let dst=unsafe{std::slice::from_raw_parts_mut(dst,dst_len)};
    let intensity=intensity as u16;
    match(sb,db){
        (1,1)=>convert::<false,false>(src,dst,w,h,si,so,intensity,avx2),
        (1,4)=>convert::<false,true>(src,dst,w,h,si,so,intensity,avx2),
        (4,1)=>convert::<true,false>(src,dst,w,h,si,so,intensity,avx2),
        (4,4)=>convert::<true,true>(src,dst,w,h,si,so,intensity,avx2),
        _=>unreachable!(),
    }
    0
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn every_alpha_and_intensity(){
        for b in 0..=255u8{for i in 0..=255u16{
            assert_eq!(inverted(b,i), (255-(u16::from(b)*i)/255)as u8);
        }}
    }
    #[test]
    fn layouts_vector_tails(){
        let Some(_) = backend() else{return;};
        for sb in [1usize,4]{for db in [1usize,4]{for w in [1usize,15,16,17,31,32,33,65,256,259]{
            for i in [0u32,1,127,254,255]{
                let mut src=vec![0x77u8;w*sb];
                let mut dst=vec![0xa7u8;w*db];
                for x in 0..w{src[x*sb+sb-1]=(x as u8).wrapping_mul(31);}
                assert_eq!(unsafe{yumi_core_alpha_invert_v1(src.as_ptr(),src.len(),dst.as_mut_ptr(),dst.len(),w as u32,1,w*sb,w*db,sb as u32,db as u32,i)},0);
                for x in 0..w{
                    assert_eq!(dst[x*db+db-1],inverted((x as u8).wrapping_mul(31),i as u16));
                    if db==4{assert_eq!(&dst[x*db..x*db+3],&[0;3]);}
                }
            }
        }}}
    }
    #[test]
    fn invalid_no_mutation(){
        let src=[1u8;16];let mut dst=[0x99u8;4];
        for i in [256,u32::MAX] {
            assert_eq!(unsafe{yumi_core_alpha_invert_v1(src.as_ptr(),16,dst.as_mut_ptr(),4,4,1,16,4,4,1,i)},-1);
            assert_eq!(dst,[0x99;4]);
        }
    }
}
