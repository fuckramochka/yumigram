// Test-only exact UTF16 comparator; no I/O or filesystem handling.
fn removed(c:u16)->bool{matches!(c,1..=31|127|0x202e|60|62|58|34|47|92|124|63|42)}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn test_filename_sanitize(src:*const u16,len:usize,dst:*mut u16,cap:usize)->isize{
 if len==0{return -2}
 if src.is_null()||dst.is_null()||len>1_000_000||cap<len{return -1}
 let input=unsafe{std::slice::from_raw_parts(src,len)};
 let out=unsafe{std::slice::from_raw_parts_mut(dst,cap)};
 let mut n=0;
 for &c in input {if !removed(c){out[n]=c;n+=1;}}
 let mut first=0;let mut last=n;
 while first<last && out[first]<=0x20{first+=1;}
 while first<last && out[last-1]<=0x20{last-=1;}
 if first==0&&last==len{return -2}
 if first!=0{out.copy_within(first..last,0)}
 (last-first) as isize
}
