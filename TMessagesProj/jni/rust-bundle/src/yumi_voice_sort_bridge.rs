//! Optional particle-triple sort capability, ABI v1.
use yumi_core::voice_triplet_sort::{sort,MAX_COUNT};
/// # Safety
/// Caller provides an exclusive initialized aligned allocation of count*3 f32 values.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_voice_triplet_sort_v1(data:*mut f32,count:usize)->i32{
    if count>MAX_COUNT||data.is_null()||!data.is_aligned(){return 0;}
    // SAFETY: the JNI owner allocates and initializes exactly count*3 elements.
    unsafe{sort(std::slice::from_raw_parts_mut(data,count*3),count) as i32}
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn invalid_ffi_and_basic_sort(){
        let mut a=[1.0f32,2.0,1.0,3.0,4.0,-1.0];
        let before=a;
        assert_eq!(unsafe{yumi_core_voice_triplet_sort_v1(std::ptr::null_mut(),2)},0);
        assert_eq!(unsafe{yumi_core_voice_triplet_sort_v1(a.as_mut_ptr(),MAX_COUNT+1)},0);
        let bad=a.as_mut_ptr().cast::<u8>().wrapping_add(1).cast::<f32>();
        assert_eq!(unsafe{yumi_core_voice_triplet_sort_v1(bad,2)},0);
        assert_eq!(a,before);
        assert_eq!(unsafe{yumi_core_voice_triplet_sort_v1(a.as_mut_ptr(),2)},1);
        assert_eq!(a,[3.0,4.0,-1.0,1.0,2.0,1.0]);
    }
}
