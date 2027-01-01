// Test-only ASCII display comparator. No Android runtime integration.
use std::fmt::Write;
fn num(out:&mut String,v:i32,pad:bool){if pad&&(0..10).contains(&v){out.push('0')}let _=write!(out,"{v}");}
fn parts(out:&mut String,h:i32,m:i32,s:i32,show:bool,pad:bool){
 if show {num(out,h,false);out.push(':');num(out,m,true)}else{num(out,m,pad)}
 out.push(':');num(out,s,true)
}
fn format(mode:i32,p:i32,d:i32,flags:i32)->Option<String>{
 let mut out=String::with_capacity(32);let is_long=flags&1!=0;let no_sec=flags&2!=0;
 let (ph,pm,ps)=(p/3600,p/60%60,p%60);let (h,m,s)=(d/3600,d/60%60,d%60);
 match mode{
  0=>{if ph!=0&&no_sec{num(&mut out,ph,false);out.push(':');num(&mut out,pm,true)}else{parts(&mut out,ph,pm,ps,ph!=0,is_long)}},
  1=>{if ph>0{num(&mut out,ph,false);out.push('h')}if pm>0{num(&mut out,pm,ph>0);out.push('m')}num(&mut out,ps,ph>0||pm>0);out.push('s')},
  2=>{if p<0{out.push('-')}num(&mut out,ph.abs(),true);out.push(':');num(&mut out,pm.abs(),true);out.push(':');num(&mut out,ps.abs(),true)},
  3=>parts(&mut out,0,p/60,ps,false,is_long),
  4=>{if d==0{parts(&mut out,ph,pm,ps,ph!=0,is_long);out.push_str(" / -:--")}else{let show=ph!=0||h!=0;parts(&mut out,ph,pm,ps,show,is_long);out.push_str(" / ");parts(&mut out,h,m,s,show,is_long)}},
  5=>{parts(&mut out,ph,pm,ps,ph!=0,true);out.push_str(" / ");parts(&mut out,h,m,s,h!=0,true)},
  6=>{let digits=p.to_string();if p<1000{return Some(digits)}let first=if digits.len()%3==0{3}else{digits.len()%3};out.push_str(&digits[..first]);for i in (first..digits.len()).step_by(3){out.push(',');out.push_str(&digits[i..i+3]);}},
  _=>return None
 }
 Some(out)
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn test_duration_format(mode:i32,p:i32,d:i32,flags:i32,dst:*mut u8,cap:usize)->isize{
 if dst.is_null()||cap==0||cap>1024{return -1}
 let Some(s)=format(mode,p,d,flags) else{return -1};
 if s.len()>=cap{return -1}
 let out=unsafe{std::slice::from_raw_parts_mut(dst,cap)};
 out[..s.len()].copy_from_slice(s.as_bytes());out[s.len()]=0;s.len() as isize
}
