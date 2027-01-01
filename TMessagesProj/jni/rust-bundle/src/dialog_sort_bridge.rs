//! Optional, caller-owned bounded dialog ordering ABI.
use std::slice;
use yumi_core::dialog_sort::{MAX_ROWS,project};
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_dialog_sort_v1(keys:*const i64,count:usize,filter_order:i32,out:*mut i32,out_len:usize)->isize{
    if count>MAX_ROWS || out_len!=count || !matches!(filter_order,0|1) ||
        count>0 && (keys.is_null()||!keys.is_aligned()||out.is_null()||!out.is_aligned()){return -1;}
    let keys=if count==0{&[]}else{unsafe{slice::from_raw_parts(keys,2*count)}};
    let out=if count==0{&mut[]}else{unsafe{slice::from_raw_parts_mut(out,out_len)}};
    project(keys,filter_order!=0,out).map_or(-1,|n|n as isize)
}
