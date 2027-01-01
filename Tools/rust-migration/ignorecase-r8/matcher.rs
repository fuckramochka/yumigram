// Test-only native search. Java owns exact Character.toLowerCase(char).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn test_folded_index(a:*const u16,n:usize,b:*const u16,m:usize)->isize{
 if m==0{return 0}if n<m{return -1}
 if a.is_null()||b.is_null()||n>16_000_000||m>16_000_000{return -1}
 let x=unsafe{std::slice::from_raw_parts(a,n)};let q=unsafe{std::slice::from_raw_parts(b,m)};
 if m<16||n<128{return x.windows(m).position(|x|x==q).map_or(-1,|i|i as isize)}
 let mut pi=vec![0usize;m];let mut j=0;
 for i in 1..m{while j>0&&q[i]!=q[j]{j=pi[j-1]}if q[i]==q[j]{j+=1}pi[i]=j;}
 j=0;for (i,&c) in x.iter().enumerate(){while j>0&&c!=q[j]{j=pi[j-1]}if c==q[j]{j+=1}if j==m{return (i+1-m) as isize;}}
 -1
}
