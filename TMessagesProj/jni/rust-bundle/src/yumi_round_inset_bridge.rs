//! Optional geometry-only circular video inset capability of ABI v1.
use yumi_core::round_inset::{project,N};

/// # Safety
/// Caller supplies aligned initialized arrays: edge 2*N, scratch 2*N,
/// rays 3*N, and distinct exclusive output 2*N floats.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_round_inset_project_v1(edge:*const f32,scratch:*const f32,rays:*const f32,
        cx:f32,cy:f32,inset:f32,out:*mut f32)->i32{
    if edge.is_null()||scratch.is_null()||rays.is_null()||out.is_null()
        || !edge.is_aligned()||!scratch.is_aligned()||!rays.is_aligned()||!out.is_aligned(){return 0;}
    // SAFETY: the JNI owner creates exclusive output and complete bounded
    // initialized arrays for the duration of the invocation.
    unsafe {project(std::slice::from_raw_parts(edge,N*2),std::slice::from_raw_parts(scratch,N*2),
        std::slice::from_raw_parts(rays,N*3),cx,cy,inset,std::slice::from_raw_parts_mut(out,N*2)) as i32}
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn ffi_requires_aligned_nonnull_arrays(){
        let edge=[0.0;2*N];let scratch=edge;let rays=[0.0;3*N];
        let mut out=[42.0;2*N];
        assert_eq!(unsafe{yumi_core_round_inset_project_v1(std::ptr::null(),scratch.as_ptr(),rays.as_ptr(),2.0,3.0,1.0,out.as_mut_ptr())},0);
        let bad=edge.as_ptr().cast::<u8>().wrapping_add(1).cast::<f32>();
        assert_eq!(unsafe{yumi_core_round_inset_project_v1(bad,scratch.as_ptr(),rays.as_ptr(),2.0,3.0,1.0,out.as_mut_ptr())},0);
        assert!(out.iter().all(|&v|v==42.0));
        assert_eq!(unsafe{yumi_core_round_inset_project_v1(edge.as_ptr(),scratch.as_ptr(),rays.as_ptr(),2.0,3.0,1.0,out.as_mut_ptr())},1);
        assert!(out.chunks_exact(2).all(|p|p==[2.0,3.0]));
    }
}
