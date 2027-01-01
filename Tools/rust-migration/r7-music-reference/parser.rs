// ASCII UTF-16 reference parsing candidate. Non-ASCII rows delegate to Java's
// exact Character.digit/Unicode-version semantics.
fn signed(s:&[u16],min:i64,max:i64)->Option<i64>{
    let mut at=0;let neg=s.first()==Some(&(b'-' as u16));
    if neg||s.first()==Some(&(b'+' as u16)){at+=1;}
    if at==s.len(){return None;}
    let limit=if neg{min}else{-max};let multmin=limit/10;
    let mut result=0i64;
    for &ch in &s[at..]{
        if ch<b'0' as u16||ch>b'9' as u16||result<multmin{return None;}
        let digit=(ch-b'0' as u16) as i64;
        result*=10;
        if result<limit+digit{return None;}
        result-=digit;
    }
    Some(if neg{result}else{-result})
}
fn parse(s:&[u16])->(i64,i64,i64){
    if s.iter().any(|&c|c>0x7f){return (-1,0,0);}
    let Some(first)=s.iter().position(|&c|c==b':' as u16)else{return (0,0,0);};
    let Some(second)=s[first+1..].iter().position(|&c|c==b':' as u16).map(|n|n+first+1)else{return (0,0,0);};
    if first==0||second==first+1||!s[second+1..].iter().any(|&c|c!=b':' as u16){return (0,0,0);}
    match (signed(&s[..first],i64::MIN,i64::MAX),signed(&s[first+1..second],i32::MIN as i64,i32::MAX as i64)){
        (Some(d),Some(m))=>(1,d,m),_=>(0,0,0)
    }
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn music_reference_parse(text:*const u16,len:usize,offsets:*const i32,count:usize,out:*mut i64)->i32{
    if len>4_194_304||count>100_000||offsets.is_null()||out.is_null()||!offsets.is_aligned()||!out.is_aligned()
            ||(len!=0&&(text.is_null()||!text.is_aligned())){return 0;}
    // SAFETY: JNI owner supplies the bounded distinct arrays and length.
    let (text,offsets,out)=unsafe{
        (if len==0{&[]}else{std::slice::from_raw_parts(text,len)},std::slice::from_raw_parts(offsets,count+1),
        std::slice::from_raw_parts_mut(out,count*3))
    };
    if offsets.first()!=Some(&0)||offsets.last()!=Some(&(len as i32))||offsets.windows(2).any(|v|v[0]>v[1]){return 0;}
    for i in 0..count{
        let (status,dialog,mid)=parse(&text[offsets[i] as usize..offsets[i+1] as usize]);
        out[i*3]=status;out[i*3+1]=dialog;out[i*3+2]=mid;
    }
    1
}
