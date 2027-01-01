//! Exact f32 heavy intersection portion of RoundVideoRenderer.offsetInwards.
//! Java retains Math.hypot normal/ray preparation; no rendering or media data.
pub const N: usize=512;
const REACH: usize=N/8;

#[derive(Clone,Copy,Default)]
struct Segment{ax:f32,ay:f32,ex:f32,ey:f32,length_sq:f32}
#[derive(Clone,Copy,Default)]
struct OffsetSegment{ax:f32,ay:f32,ex:f32,ey:f32,cross:f32}

#[inline]
fn clamp01(x:f32)->f32{if x<=0.0{0.0}else if x>1.0{1.0}else{x}}

#[inline]
fn distance(px:f32,py:f32,edge:&[Segment;N],around:usize)->f32{
    let mut best=f32::MAX;
    for w in 0..REACH*2 {
        let j=(around+N-REACH+w)&(N-1);
        let e=edge[j];
        let t=if e.length_sq>0.0 {clamp01(((px-e.ax)*e.ex+(py-e.ay)*e.ey)/e.length_sq)}else{0.0};
        let dx=px-(e.ax+e.ex*t);let dy=py-(e.ay+e.ey*t);
        let sq=dx*dx+dy*dy;
        if sq<best{best=sq;}
    }
    (best as f64).sqrt() as f32
}

pub fn project(edge:&[f32],scratch:&[f32],rays:&[f32],cx:f32,cy:f32,inset:f32,out:&mut[f32])->bool{
    // The actual UI geometry fits in this conservative finite numeric domain.
    if edge.len()!=2*N||scratch.len()!=2*N||rays.len()!=3*N||out.len()!=2*N
        || !inset.is_finite()||inset<=0.0||inset>1_000_000.0
        || !cx.is_finite()||cx.abs()>1_000_000.0||!cy.is_finite()||cy.abs()>1_000_000.0
        || edge.iter().chain(scratch).chain(rays).any(|v|!v.is_finite()||v.abs()>4_000_000.0)
        || rays.chunks_exact(3).any(|r|r[0]<0.0||r[1].abs()>1.001||r[2].abs()>1.001) {return false;}
    // Each source segment is reused for 128 rays and multiple passes.
    // Precompute the identical Java subtraction/multiplication once.
    let mut source=[Segment::default();N];
    let mut offset=[OffsetSegment::default();N];
    for j in 0..N{
        let k=(j+1)&(N-1);
        let ax=edge[j*2];let ay=edge[j*2+1];
        let ex=edge[k*2]-ax;let ey=edge[k*2+1]-ay;
        source[j]=Segment{ax,ay,ex,ey,length_sq:ex*ex+ey*ey};
        let ax=scratch[j*2]-cx;let ay=scratch[j*2+1]-cy;
        let ex=scratch[k*2]-scratch[j*2];let ey=scratch[k*2+1]-scratch[j*2+1];
        // Numerator of t is independent of the ray. Preserve exact f32
        // evaluation, then reuse instead of repeating per intersection.
        offset[j]=OffsetSegment{ax,ay,ex,ey,cross:ax*ey-ay*ex};
    }
    for i in 0..N {
        let radius=rays[i*3];let ux=rays[i*3+1];let uy=rays[i*3+2];
        if radius<=inset {out[i*2]=cx;out[i*2+1]=cy;continue;}
        let mut nearest=f32::MAX;
        for w in 0..REACH*2 {
            let j=(i+N-REACH+w)&(N-1);
            let e=offset[j];
            let denominator=ux*e.ey-uy*e.ex;
            if denominator.abs()<1e-9{continue;}
            let t=e.cross/denominator;
            // The exact Java predicate requires 0<t<nearest regardless of s.
            // Avoid the second division for candidates that cannot win.
            if !(t>0.0&&t<nearest){continue;}
            let s=(e.ax*uy-e.ay*ux)/denominator;
            if s>=0.0&&s<=1.0{nearest=t;}
        }
        let mut d=if nearest==f32::MAX{radius-inset}else{nearest.min(radius-inset*0.5)};
        for _ in 0..4{
            if d<=0.0{break;}
            let gap=distance(cx+ux*d,cy+uy*d,&source,i);
            if gap>=inset*0.99{break;}
            d=(d-(inset-gap)).max(0.0);
        }
        out[i*2]=cx+ux*d;out[i*2+1]=cy+uy*d;
    }
    out.iter().all(|v|v.is_finite())
}


#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn center_rays_and_bad_inputs(){
        let edge=[0.0;2*N];
        let scratch=edge;
        let mut rays=[0.0;3*N];
        let mut out=[42.0;2*N];
        assert!(project(&edge,&scratch,&rays,2.0,3.0,1.0,&mut out));
        assert!(out.chunks_exact(2).all(|p|p==[2.0,3.0]));
        out.fill(42.0);
        rays[1]=f32::NAN;
        assert!(!project(&edge,&scratch,&rays,2.0,3.0,1.0,&mut out));
        assert!(out.iter().all(|&v|v==42.0));
        rays[1]=2.0;
        assert!(!project(&edge,&scratch,&rays,2.0,3.0,1.0,&mut out));
        assert!(out.iter().all(|&v|v==42.0));
    }
}
