//! Optional one-shot avatar placeholder conversion. No persistent frame handles.
use yumi_core::avatar_i420::convert;

fn range(p: usize, n: usize) -> Option<(usize, usize)> { Some((p,p.checked_add(n)?)) }

/// # Safety
/// Input is an initialized exclusive-call u32 buffer of w*h elements.
/// Output planes refer to writable initialized memory with the provided lengths.
/// All allocation lifetimes extend through this call; pointers are never retained.
#[unsafe(no_mangle)]

pub unsafe extern "C" fn yumi_core_avatar_i420_v1(px:*const u32,w:usize,h:usize,y:*mut u8,ny:usize,u:*mut u8,nu:usize,v:*mut u8,nv:usize,sy:usize,su:usize,sv:usize)->i32{
    if w==0||h==0||w>1024||h>1024||px.is_null()||!px.is_aligned()||y.is_null()||u.is_null()||v.is_null()
        ||ny>16_777_216||nu>16_777_216||nv>16_777_216{return 0;}
    let ranges = [range(px as usize, w*h*4), range(y as usize, ny), range(u as usize, nu), range(v as usize, nv)];
    let [Some(a),Some(b),Some(c),Some(d)] = ranges else { return 0; };
    let ranges = [a,b,c,d];
    for i in 0..ranges.len() {
        for j in i+1..ranges.len() {
            if ranges[i].0 < ranges[j].1 && ranges[j].0 < ranges[i].1 { return 0; }
        }
    }
    // Caller owns these allocations; bounds/aliasing additionally checked above.
    unsafe{convert(std::slice::from_raw_parts(px,w*h),w,h,std::slice::from_raw_parts_mut(y,ny),
        std::slice::from_raw_parts_mut(u,nu),std::slice::from_raw_parts_mut(v,nv),sy,su,sv) as i32}
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rejects_overlap_and_bad_shape_without_writing() {
        let input = [0xff123456u32;4];
        let mut y = [67u8;4]; let mut u = [67u8;1]; let mut v = [67u8;1];
        let (py,pu,pv)=(y.as_mut_ptr(),u.as_mut_ptr(),v.as_mut_ptr());
        unsafe {
            assert_eq!(yumi_core_avatar_i420_v1(input.as_ptr(),2,2,py,4,py,1,pv,1,2,1,1),0);
            assert_eq!(yumi_core_avatar_i420_v1(input.as_ptr(),2,2,py,3,pu,1,pv,1,2,1,1),0);
            assert_eq!(yumi_core_avatar_i420_v1(input.as_ptr(),2,2,py,4,pu,1,pv,1,1,1,1),0);
            assert_eq!(yumi_core_avatar_i420_v1(input.as_ptr().cast::<u8>().add(1).cast(),2,2,py,4,pu,1,pv,1,2,1,1),0);
            assert_eq!(yumi_core_avatar_i420_v1(input.as_ptr(),0,2,py,4,pu,1,pv,1,2,1,1),0);
            assert_eq!(yumi_core_avatar_i420_v1(std::ptr::null(),2,2,py,4,pu,1,pv,1,2,1,1),0);
            assert_eq!((y,u,v),([67;4],[67;1],[67;1]));
            assert_eq!(yumi_core_avatar_i420_v1(input.as_ptr(),2,2,py,4,pu,1,pv,1,2,1,1),1);
            assert_ne!(y,[67;4]);
        }
    }
}
