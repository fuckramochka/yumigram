//! Optional pure downscaled segmentation-mask endpoint capability, ABI v1.
use yumi_core::sticker_boundary::scan;

/// # Safety
/// Caller provides an aligned initialized w*h pixel input and a distinct
/// writable 2*(w+h) integer result array for the duration of this call.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_sticker_boundary_v1(pixels:*const i32,w:usize,h:usize,out:*mut i32)->i32{
    if !(2..=512).contains(&w)||!(2..=512).contains(&h)||pixels.is_null()||out.is_null()||!pixels.is_aligned()||!out.is_aligned(){return 0;}
    // SAFETY: bounded, distinct arrays owned by the JNI caller.
    unsafe{scan(std::slice::from_raw_parts(pixels,w*h),w,h,std::slice::from_raw_parts_mut(out,2*(w+h))) as i32}
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn rejects_wrong_dimensions_null_or_misalignment(){
        let image=[1;4];let mut out=[42;8];
        assert_eq!(unsafe{yumi_core_sticker_boundary_v1(image.as_ptr(),513,2,out.as_mut_ptr())},0);
        assert_eq!(unsafe{yumi_core_sticker_boundary_v1(std::ptr::null(),2,2,out.as_mut_ptr())},0);
        let bad=image.as_ptr().cast::<u8>().wrapping_add(1).cast::<i32>();
        assert_eq!(unsafe{yumi_core_sticker_boundary_v1(bad,2,2,out.as_mut_ptr())},0);
        assert_eq!(out,[42;8]);
        assert_eq!(unsafe{yumi_core_sticker_boundary_v1(image.as_ptr(),2,2,out.as_mut_ptr())},1);
        assert_eq!(out,[0,1,0,1,0,1,0,1]);
    }
}
