//! Optional render-only Yumior contour capability of Yumi ABI v1.
use yumi_core::yumior_contour::{project, SEGMENTS, PAIRS, PARAMS, MAX_CONTOURS};

/// # Safety
/// Nonoverlapping initialized input arrays and distinct output of the stated
/// lengths; all pointers aligned and valid for the duration of the call.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_yumior_contour_batch_v1(
    cos:*const f32,sin:*const f32,base:*const f32,params:*const f32,xy:*mut f32,count:usize
) -> i32 {
    if count==0 || count>MAX_CONTOURS || cos.is_null() || sin.is_null() || base.is_null() || params.is_null() || xy.is_null()
        || !cos.is_aligned() || !sin.is_aligned() || !base.is_aligned() || !params.is_aligned() || !xy.is_aligned() {
        return 0;
    }
    // SAFETY: bounded distinct allocations guaranteed by the JNI owner.
    unsafe {
        project(std::slice::from_raw_parts(cos,SEGMENTS),std::slice::from_raw_parts(sin,SEGMENTS),
        std::slice::from_raw_parts(base,SEGMENTS),std::slice::from_raw_parts(params,count*PARAMS),
        std::slice::from_raw_parts_mut(xy,count*PAIRS*2)) as i32
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ffi_rejects_bad_count_and_null() {
        let basis=[1.0;SEGMENTS];
        let p=[0.0,1.0,0.0,1.0,1.0,0.0,0.0,0.0,1.0,1.0,1.0];
        let mut out=[42.0;PAIRS*2];
        for count in [0,MAX_CONTOURS+1] {
            assert_eq!(unsafe{yumi_core_yumior_contour_batch_v1(basis.as_ptr(),basis.as_ptr(),basis.as_ptr(),p.as_ptr(),out.as_mut_ptr(),count)},0);
        }
        assert_eq!(unsafe{yumi_core_yumior_contour_batch_v1(std::ptr::null(),basis.as_ptr(),basis.as_ptr(),p.as_ptr(),out.as_mut_ptr(),1)},0);
        assert!(out.iter().all(|&v|v==42.0));
        assert_eq!(unsafe{yumi_core_yumior_contour_batch_v1(basis.as_ptr(),basis.as_ptr(),basis.as_ptr(),p.as_ptr(),out.as_mut_ptr(),1)},1);
        assert!(out.iter().all(|&v|v==1.0));
    }
}
