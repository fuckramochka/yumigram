//! Caller-owned bounded ABI for preclassified TextStyleRun composition.
use std::slice;
use yumi_core::style_runs::{MAX_ENTITIES,MAX_RUNS,project};

#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_style_runs_v1(rows:*const i32,count:usize,out:*mut i32,out_len:usize)->isize{
    if count>MAX_ENTITIES || out_len!=2+4*MAX_RUNS || out.is_null() || !out.is_aligned() ||
        count>0 && (rows.is_null() || !rows.is_aligned()) {return -1;}
    let rows=if count==0{&[]}else{unsafe{slice::from_raw_parts(rows,4*count)}};
    let out=unsafe{slice::from_raw_parts_mut(out,out_len)};
    project(rows,out).map_or(-1,|len|len as isize)
}
