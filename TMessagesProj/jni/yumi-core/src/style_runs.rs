//! Pure composition of already-classified Java TextStyleRun records.
//! Text contents, TLRPC objects, links, flags and Android spans stay Java-owned.
//! Exact safe-path semantics: OR active flags, choose URL owner with greatest
//! start and stable source-row tie, coalesce equivalent contiguous segments,
//! clear the entire result when it would exceed 1000 output runs.
use std::{cmp::Reverse, collections::BinaryHeap};

pub const MAX_ENTITIES: usize = 1000;
pub const MAX_RUNS: usize = 1000;
pub const WIRE_MAGIC: i32 = 0x53545931; // STY1

#[inline]
fn start(rows:&[i32],i:usize)->i32 {rows[4*i]}
#[inline]
fn end(rows:&[i32],i:usize)->i32 {rows[4*i+1]}
#[inline]
fn flags(rows:&[i32],i:usize)->u32 {rows[4*i+2] as u32}
#[inline]
fn url(rows:&[i32],i:usize)->i32 {rows[4*i+3]}

/// `rows`: [start,end,flags,canonical_url_row] * count; first three fields
/// come from Java's existing validation/classification. Rows are already
/// stable-sorted by start. URL -1 means no object, otherwise the canonical
/// first row carrying that Java object identity. No identity leaves this call.
/// `out`: caller-owned, length 2+4*MAX_RUNS, return written integers or None.
/// None means legacy fallback. Empty result with header is distinct from error.
pub fn project(rows:&[i32],out:&mut[i32])->Option<usize>{
    if rows.len()%4!=0 || rows.len()/4>MAX_ENTITIES || out.len()!=2+4*MAX_RUNS {return None;}
    let n=rows.len()/4;
    for i in 0..n {
        let s=start(rows,i);let e=end(rows,i);let u=url(rows,i);
        if s<0 || e<=s || i>0 && s<start(rows,i-1) || u < -1 || u > i as i32 {return None;}
        if u>=0 && (url(rows,u as usize)!=u ||
            start(rows,u as usize)!=s || end(rows,u as usize)!=e) {return None;}
    }
    out[0]=WIRE_MAGIC;out[1]=0;
    if n==0{return Some(2);}
    // End-order sort, keeping start order supplied by Java unchanged.
    let mut ends=Vec::new();
    ends.try_reserve_exact(n).ok()?;
    ends.extend(0..n);
    ends.sort_unstable_by_key(|&i|(end(rows,i),i));
    // Active URL records ordered by greatest start, then earliest input row.
    // Lazy expiration of ended records does not change tie/identity policy.
    let mut owners:BinaryHeap<(i32,Reverse<usize>)>=BinaryHeap::new();
    owners.try_reserve_exact(n).ok()?;
    let mut bit_counts=[0u16;32];
    let mut aggregate=0u32;
    let mut active=0usize;
    let (mut si,mut ei)=(0usize,0usize);
    let mut prev=start(rows,0);
    let mut count=0usize;
    while si<n || ei<n {
        let pos=match (si<n,ei<n){
            (true,true)=>start(rows,si).min(end(rows,ends[ei])),
            (true,false)=>start(rows,si),
            (false,true)=>end(rows,ends[ei]),
            _ => return None,
        };
        if pos>prev && active!=0 {
            while let Some(&(_,Reverse(i)))=owners.peek(){
                if end(rows,i)>prev{break;}
                owners.pop();
            }
            let owner=owners.peek().map_or(-1,|&(_,Reverse(i))|url(rows,i));
            if count>0 {
                let p=2+4*(count-1);
                if out[p+1]==prev && out[p+2]==aggregate as i32 && out[p+3]==owner {
                    out[p+1]=pos;
                }else{
                    if count==MAX_RUNS{out[1]=0;return Some(2);}
                    let p=2+4*count;out[p..p+4].copy_from_slice(&[prev,pos,aggregate as i32,owner]);count+=1;
                }
            }else{
                out[2..6].copy_from_slice(&[prev,pos,aggregate as i32,owner]);count=1;
            }
        }
        while ei<n && end(rows,ends[ei])==pos{
            let i=ends[ei];
            active=active.checked_sub(1)?;
            let mut mask=flags(rows,i);
            while mask!=0{
                let b=mask.trailing_zeros() as usize;
                mask &= mask-1;
                bit_counts[b]=bit_counts[b].checked_sub(1)?;
                if bit_counts[b]==0 {aggregate&=!(1u32<<b);}
            }
            ei+=1;
        }
        while si<n && start(rows,si)==pos{
            active+=1;
            let mut mask=flags(rows,si);
            while mask!=0{
                let b=mask.trailing_zeros() as usize;
                mask &= mask-1;
                bit_counts[b]+=1;
                aggregate|=1u32<<b;
            }
            if url(rows,si)>=0 {owners.push((pos,Reverse(si)));}
            si+=1;
        }
        prev=pos;
    }
    if active!=0 || aggregate!=0{return None;}
    out[1]=count as i32;
    Some(2+4*count)
}

#[cfg(test)] mod tests {
    use super::*;
    fn run(rows:&[i32])->Option<Vec<i32>>{
        let mut out=vec![0;2+4*MAX_RUNS];
        let n=project(rows,&mut out)?;out.truncate(n);Some(out)
    }
    #[test] fn stable_url_and_flags(){
        assert_eq!(run(&[0,10,1,0, 2,8,2,1, 2,9,4,2, 10,12,1,-1]).unwrap(),
            vec![WIRE_MAGIC,5,0,2,1,0,2,8,7,1,8,9,5,2,9,10,1,0,10,12,1,-1]);
    }
    #[test] fn duplicate_identity_merge(){
        assert_eq!(run(&[0,10,1,0, 0,10,1,0, 2,8,0,-1]).unwrap(),vec![WIRE_MAGIC,1,0,10,1,0]);
    }
    #[test] fn gaps_and_zero_flags(){
        assert_eq!(run(&[0,2,0,-1,3,4,0,-1,4,6,0,-1]).unwrap(),vec![WIRE_MAGIC,2,0,2,0,-1,3,6,0,-1]);
    }
    #[test] fn invalid_input(){
        assert!(run(&[1,0,0,-1]).is_none());
        assert!(run(&[1,2,0,1]).is_none());
        assert!(run(&[1,3,0,0,2,3,0,0]).is_none());
    }
    #[test] fn cap_clears_all(){
        let mut rows=vec![0,3000,1,0];
        for i in 0..999{rows.extend_from_slice(&[1+i*2,2+i*2,2,-1]);}
        assert_eq!(run(&rows).unwrap(),vec![WIRE_MAGIC,0]);
    }
}
