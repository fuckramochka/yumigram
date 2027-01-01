//! Exact StoryCaptions PCM16 box-filter to 16 kHz mono. No codec or ASR state.
const MAX_INPUT:usize=262_144;
const MAX_OUTPUT:usize=65_536;

#[inline]
fn sum(input:&[i16],swap:bool)->i32 {
    if swap {input.iter().fold(0i32,|a,&b|a.wrapping_add(b.swap_bytes() as i32))}
    else{input.iter().fold(0i32,|a,&b|a.wrapping_add(b as i32))}
}

pub fn convert(input:&[i16], swap:bool, rate:u32, ch:usize, mut pos:f64, out:&mut[f32])->Option<(usize,f64)> {
    if input.len()>MAX_INPUT || out.len()>MAX_OUTPUT || !(8_000..=384_000).contains(&rate) || !(1..=8).contains(&ch)
        || !pos.is_finite() || !(0.0..=128.0).contains(&pos) {return None;}
    let frames=input.len()/ch;
    let step=rate as f64/16000.0;
    // Common integer sample-rate multiples with integer residual phase: all
    // Java f64 additions are exact at these bounded frame counts. Chunking is
    // therefore the same box coverage, not an approximate resampler.
    if rate%16000==0 && pos.fract()==0.0 && pos<frames as f64 {
        let start=pos as usize;
        let integer_step=(rate/16000) as usize;
        let count=(frames-start).div_ceil(integer_step);
        if count>out.len(){return None;}
        let src=&input[start*ch..frames*ch];
        if integer_step==1 && ch==1 && !swap {
            for (dst,&value) in out[..count].iter_mut().zip(src) {
                *dst=value as f32/32768.0f32;
            }
        } else {
            for (dst,chunk) in out[..count].iter_mut().zip(src.chunks(integer_step*ch)) {
                *dst=sum(chunk,swap) as f32/chunk.len() as f32/32768.0f32;
            }
        }
        return Some((count,(start+count*integer_step) as f64-frames as f64));
    }
    let mut written=0;
    // Match Java exactly: repeated f64 addition, int truncation, included
    // endpoint clamp, signed int sum and two f32 divisions in that order.
    // Do not replace with a phase accumulator formula or different resampler.
    while pos<frames as f64 {
        if written>=out.len(){return None;}
        let i0=pos as usize;
        let i1=(i0+1).max(frames.min((pos+step) as usize));
        let s=sum(&input[i0*ch..i1*ch],swap);
        out[written]=s as f32/((i1-i0)*ch) as f32/32768.0f32;
        written+=1;
        pos+=step;
    }
    Some((written,pos-frames as f64))
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_caption_pcm_v1(input:*const i16,input_len:usize,swap:u8,rate:u32,ch:u32,pos:f64,
    out:*mut f32,out_len:usize,new_pos:*mut f64)->i32 {
    if input.is_null()||!input.is_aligned()||out.is_null()||!out.is_aligned()||new_pos.is_null()||!new_pos.is_aligned()
        ||input_len>MAX_INPUT||out_len==0||out_len>MAX_OUTPUT||swap>1{return -1;}
    let Some(input_end)=(input as usize).checked_add(input_len*2) else{return -1;};
    let Some(out_end)=(out as usize).checked_add(out_len*4) else{return -1;};
    let Some(pos_end)=(new_pos as usize).checked_add(8) else{return -1;};
    let overlap=|a:usize,b:usize,c:usize,d:usize|a<d&&c<b;
    if overlap(input as usize,input_end,out as usize,out_end)||overlap(input as usize,input_end,new_pos as usize,pos_end)
        ||overlap(out as usize,out_end,new_pos as usize,pos_end){return -1;}
    let input=unsafe{std::slice::from_raw_parts(input,input_len)};let out=unsafe{std::slice::from_raw_parts_mut(out,out_len)};
    match convert(input,swap!=0,rate,ch as usize,pos,out){Some((written,pos))=>{unsafe{*new_pos=pos};written as i32},None=>-1}
}

#[cfg(test)]
mod tests {
    use super::*;
    fn oracle(input:&[i16],swap:bool,rate:u32,ch:usize,mut pos:f64)->(Vec<f32>,f64){
        let frames=input.len()/ch;let step=rate as f64/16000.0;let mut out=Vec::new();
        while pos<frames as f64{
            let i0=pos as usize;let i1=(i0+1).max(frames.min((pos+step) as usize));
            let mut sum=0i32;for i in i0..i1{for c in 0..ch{let b=input[i*ch+c];sum=sum.wrapping_add(if swap{b.swap_bytes()as i32}else{b as i32});}}
            out.push(sum as f32/((i1-i0)*ch) as f32/32768f32);pos+=step;
        } (out,pos-frames as f64)
    }
    #[test]
    fn exact_integer_and_fractional_phase_bits(){
        let mut seed=0x584c7be1u32;
        for rate in [8000,11025,16000,22050,32000,44100,48000,96000,192000,384000] {
            for ch in 1..=8 {for frames in [0,1,2,7,31,128,1024,4096] {for pos in [-0.0,0.0,1.0,0.375,3.1,24.0] {
                let mut input=vec![0i16;frames*ch+ch-1];for s in &mut input{seed^=seed<<13;seed^=seed>>17;seed^=seed<<5;*s=seed as i16;}
                for swap in [false,true]{let (old,old_pos)=oracle(&input,swap,rate,ch,pos);let mut out=vec![123f32;old.len()+2];let (n,new_pos)=convert(&input,swap,rate,ch,pos,&mut out).unwrap();
                    assert_eq!(n,old.len());assert_eq!(new_pos.to_bits(),old_pos.to_bits());
                    assert!(old.iter().zip(&out).all(|(x,y)|x.to_bits()==y.to_bits()));assert!(out[n..].iter().all(|x|*x==123f32));}
            }}}
        }
    }
    #[test]
    fn invalid_bounds_and_output_budget(){
        let input=[1i16,2,3,4];let mut out=[42f32;1];let mut pos=123.0;
        assert!(convert(&input,false,0,1,0.0,&mut out).is_none());assert_eq!(out,[42f32]);
        assert_eq!(unsafe{yumi_core_caption_pcm_v1(input.as_ptr(),input.len(),0,16000,1,0.0,out.as_mut_ptr(),out.len(),&mut pos)},-1);
        assert_eq!(pos,123.0); // scratch may be partially filled but never published by JNI
        assert_eq!(unsafe{yumi_core_caption_pcm_v1(std::ptr::null(),input.len(),0,16000,1,0.0,out.as_mut_ptr(),out.len(),&mut pos)},-1);
    }
}
