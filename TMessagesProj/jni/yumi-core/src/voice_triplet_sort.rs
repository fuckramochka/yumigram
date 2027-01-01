//! Stable raw-payload float triple ordering matching Java Float.compare.
pub const MAX_COUNT:usize=4096;

pub fn sort(data:&mut[f32],count:usize)->bool{
    if count>MAX_COUNT||data.len()<count*3{return false;}
    if count<2{return true;}
    let mut copy=Vec::new();
    let mut order=Vec::new();
    // Native allocation pressure falls back to the Java owner instead of
    // mutating input or aborting inside an optional candidate allocation.
    if copy.try_reserve_exact(count*3).is_err()||order.try_reserve_exact(count).is_err(){return false;}
    copy.extend_from_slice(&data[..count*3]);
    for i in 0..count{
        let value=copy[i*3+2];
        let bits=if value.is_nan(){0x7fc00000i32}else{value.to_bits() as i32};
        let sortable=bits^((bits>>31)&0x7fffffff);
        order.push(((sortable as i64)<<32)|i as i64);
    }
    // Source-index tie-break makes unstable primitive sort stable by float key.
    order.sort_unstable();
    for (i,key) in order.iter().enumerate(){
        let j=(*key as u32) as usize;
        data[i*3..i*3+3].copy_from_slice(&copy[j*3..j*3+3]);
    }
    true
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn stable_signed_zero_nan_and_unchanged_tail(){
        let nan_a=f32::from_bits(0x7fc00001);
        let nan_b=f32::from_bits(0xff800001);
        let mut data=[1.0,2.0,nan_a,3.0,4.0,0.0,5.0,6.0,-0.0,7.0,8.0,nan_b,42.0];
        assert!(sort(&mut data,4));
        assert_eq!(data[0],5.0);assert_eq!(data[2].to_bits(),(-0.0f32).to_bits());
        assert_eq!(data[3],3.0);assert_eq!(data[5].to_bits(),0.0f32.to_bits());
        assert_eq!(data[6],1.0);assert_eq!(data[8].to_bits(),nan_a.to_bits());
        assert_eq!(data[9],7.0);assert_eq!(data[11].to_bits(),nan_b.to_bits());
        assert_eq!(data[12],42.0);
        let before=data.map(f32::to_bits);
        assert!(!sort(&mut data,MAX_COUNT+1));
        assert_eq!(data.map(f32::to_bits),before);
    }
}
