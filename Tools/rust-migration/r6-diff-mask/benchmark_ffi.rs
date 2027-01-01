#[path="diff_mask.rs"]mod diff_mask;
use std::slice;
#[unsafe(no_mangle)]
pub unsafe extern "C" fn r6_diff_mask(input:*const u16,len:usize,out:*mut u16)->i32{
    if len>diff_mask::MAX_UNITS || len>0&&(input.is_null()||!input.is_aligned()||out.is_null()||!out.is_aligned()){return -1;}
    let input=if len==0{&[]}else{unsafe{slice::from_raw_parts(input,len)}};
    let out=if len==0{&mut[]}else{unsafe{slice::from_raw_parts_mut(out,len)}};
    diff_mask::project(input,out).map_or(-1,|_|0)
}
