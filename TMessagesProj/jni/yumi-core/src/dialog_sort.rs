//! Stable ordering permutation over already-snapshotted Java dialog sort keys.
//! No dialog IDs, draft contents, account/session state, or Android objects.
pub const MAX_ROWS: usize = 20_000;

/// Each row: [tier, signed order value]. Tiers: 0 folder pinned,
/// 1 folder not pinned, 2 ordinary pinned, 3 ordinary not pinned.
/// Within pinned tiers filter mode sorts ascending, ordinary descending.
/// Within all unpinned tiers sort descending date. Equal keys retain input order.
pub fn project(keys:&[i64],filter_order:bool,out:&mut[i32])->Option<usize>{
    if keys.len()%2!=0 || keys.len()/2>MAX_ROWS || out.len()!=keys.len()/2{return None;}
    let n=out.len();
    for i in 0..n{
        let t=keys[2*i];let v=keys[2*i+1];
        if !(0..=3).contains(&t) || t%2==0 && !(i32::MIN as i64..=i32::MAX as i64).contains(&v){return None;}
        out[i]=i as i32;
    }
    // Index tie break makes unstable in-place sort produce the exact stable
    // Java result without native auxiliary allocation.
    out.sort_unstable_by(|&a,&b|{
        let i=a as usize;let j=b as usize;
        let ti=keys[2*i];let tj=keys[2*j];
        ti.cmp(&tj).then_with(||{
            let vi=keys[2*i+1];let vj=keys[2*j+1];
            if filter_order && ti%2==0{vi.cmp(&vj)}else{vj.cmp(&vi)}
        }).then_with(||a.cmp(&b))
    });
    Some(n)
}

#[cfg(test)]mod tests{
    use super::*;
    #[test]fn both_orders_stable(){
        let rows=[3,123,0,5,2,-3,1,5,3,123,2,4,0,-1,1,i64::MAX,3,i64::MIN];
        let mut out=[0;9];
        assert_eq!(project(&rows,false,&mut out),Some(9));
        assert_eq!(out,[1,6,7,3,5,2,0,4,8]);
        assert_eq!(project(&rows,true,&mut out),Some(9));
        assert_eq!(out,[6,1,7,3,2,5,0,4,8]);
    }
    #[test]fn invalid_shape_and_tier(){
        assert!(project(&[0],false,&mut []).is_none());
        assert!(project(&[4,2],false,&mut[0]).is_none());
        assert!(project(&[2,i64::MAX],false,&mut[0]).is_none());
        assert_eq!(project(&[],false,&mut[]),Some(0));
    }
}
