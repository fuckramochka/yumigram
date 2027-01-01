//! Existing ID3v2 de-unsynchronization: remove original FF 00's zero byte.
//! In-place prefix shrink; untouched tail and exact previous-original-byte state.
const MAX_BYTES:usize=8*1024*1024;
const LO:u64=0x0101010101010101;
const HI:u64=0x8080808080808080;
#[inline]
fn zero_lanes(x:u64)->u64 { x.wrapping_sub(LO)&!x&HI }

pub fn compact(bytes:&mut [u8])->usize {
    let mut read=0;let mut write=0;let mut ff=false;
    while read+8<=bytes.len() {
        let chunk:[u8;8]=bytes[read..read+8].try_into().unwrap();
        let word=u64::from_le_bytes(chunk);
        // Zero-lane detection may have borrow false positives, never misses
        // a true zero. Check every uncertain block with exact scalar logic.
        // Shift aligns each next byte with its original predecessor; carry
        // separately handles FF at the previous block's last byte.
        if !(ff&&chunk[0]==0) && zero_lanes(!word)&zero_lanes(word>>8)==0 {
            if write!=read { bytes[write..write+8].copy_from_slice(&chunk); }
            write+=8;ff=chunk[7]==0xff;
        } else {
            for b in chunk {
                if !ff || b!=0 { bytes[write]=b;write+=1; }
                ff=b==0xff;
            }
        }
        read+=8;
    }
    while read<bytes.len() {
        let b=bytes[read];
        if !ff || b!=0 { bytes[write]=b;write+=1; }
        ff=b==0xff;read+=1;
    }
    write
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_id3_unsync_v1(bytes:*mut u8,len:usize)->i32 {
    if len>MAX_BYTES || (len>0&&bytes.is_null()) {return -1;}
    if len==0{return 0;}
    if (bytes as usize).checked_add(len).is_none() {return -1;}
    let bytes=unsafe{std::slice::from_raw_parts_mut(bytes,len)};
    compact(bytes) as i32
}

#[cfg(test)]
mod tests {
    use super::*;
    fn oracle(bytes:&mut[u8])->usize {
        let mut ff=false;let mut len=0;
        for i in 0..bytes.len(){let b=bytes[i];if !ff||b!=0{bytes[len]=b;len+=1;}ff=b==255;}
        len
    }
    #[test]
    fn exact_entire_array_and_cross_block_carry(){
        for len in 0..=10 {
            for mut digits in 0..3usize.pow(len as u32) {
                let mut input=vec![0;len];for b in &mut input{*b=[0,1,255][digits%3];digits/=3;}
                let mut expected=input.clone();let n=oracle(&mut expected);
                assert_eq!(compact(&mut input),n);assert_eq!(input,expected);
            }
        }
        let mut seed=0x79d42f03u32;
        for len in 0..4096 {
            let mut input=vec![0;len];for b in &mut input{seed^=seed<<13;seed^=seed>>17;seed^=seed<<5;*b=if len%3==0{[0,1,255][seed as usize%3]}else{seed as u8};}
            let mut expected=input.clone();let n=oracle(&mut expected);
            assert_eq!(compact(&mut input),n);assert_eq!(input,expected);
        }
    }
    #[test]
    fn reject_without_mutation_at_ffi_boundary(){
        let mut bytes=[255,0,0,1,255,0,2];let old=bytes;
        assert_eq!(unsafe{yumi_core_id3_unsync_v1(bytes.as_mut_ptr(),MAX_BYTES+1)},-1);
        assert_eq!(bytes,old);
        assert_eq!(unsafe{yumi_core_id3_unsync_v1(std::ptr::null_mut(),1)},-1);
        assert_eq!(unsafe{yumi_core_id3_unsync_v1(std::ptr::null_mut(),0)},0);
        assert_eq!(unsafe{yumi_core_id3_unsync_v1(bytes.as_mut_ptr(),bytes.len())},5);
        assert_eq!(bytes,[255,0,1,255,2,0,2]);
    }
}
