// Test-only comparator for the fixed-US short-counter display.
use std::fmt::Write;
#[unsafe(no_mangle)]
pub unsafe extern "C" fn test_short_number(mut n:i32,out:*mut u8,cap:usize,rounded:*mut i32)->isize{
 if out.is_null()||cap==0||cap>1024{return -1}
 let mut last=0;let mut k=0;
 while n/1000>0{k+=1;last=(n%1000)/100;n/=1000;}
 if !rounded.is_null(){let mut v=f64::from(n)+f64::from(last)/10.;for _ in 0..k{v*=1000.};unsafe{*rounded=v as i32};}
 let mut s=String::with_capacity(16);let _=write!(s,"{n}");
 if k>0{if last!=0{let _=write!(s,".{last}");}if k==2{s.push('M')}else{for _ in 0..k{s.push('K')}}}
 if s.len()>=cap{return -1}let dst=unsafe{std::slice::from_raw_parts_mut(out,cap)};dst[..s.len()].copy_from_slice(s.as_bytes());dst[s.len()]=0;s.len() as isize
}
