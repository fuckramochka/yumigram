//! QA-only batched render contour arithmetic. All physics, trigonometric
//! constants, hit testing and ownership remain Java.
pub const SEGMENTS: usize = 48;
pub const PAIRS: usize = 49;
pub const PARAMS: usize = 11;
pub const MAX_CONTOURS: usize = 65;

#[inline]
fn clamp01(v: f32) -> f32 {
    if v <= 0.0 { 0.0 } else if v > 1.0 { 1.0 } else { v }
}

pub fn project(cos: &[f32], sin: &[f32], base: &[f32], params: &[f32], xy: &mut [f32]) -> bool {
    let count = params.len()/PARAMS;
    if count == 0 || count > MAX_CONTOURS || params.len()!=count*PARAMS || xy.len()!=count*PAIRS*2
        || cos.len()!=SEGMENTS || sin.len()!=SEGMENTS || base.len()!=SEGMENTS
        || cos.iter().chain(sin).chain(base).chain(params).any(|v| !v.is_finite()) {
        return false;
    }
    // Every input is a finite value from an exact Java snapshot, but reject
    // invalid scale divisor before modifying the caller's output.
    if params.chunks_exact(PARAMS).any(|p| p[4] <= 0.0) { return false; }
    for (p, out) in params.chunks_exact(PARAMS).zip(xy.chunks_exact_mut(PAIRS*2)) {
        let (pull, wx, wy, along, across, dent, dx, dy, scale, stretch_x, stretch_y) =
            (p[0],p[1],p[2],p[3],p[4],p[5],p[6],p[7],p[8],p[9],p[10]);
        for j in 0..SEGMENTS {
            let ca=cos[j]; let sa=sin[j]; let mut r=base[j];
            let t=clamp01((ca*dx+sa*dy-0.2)/0.8);
            let bump=t*t*(3.0-2.0*t);
            r+=dent*(0.20-1.4*bump);
            let ux=ca*r; let uy=sa*r;
            let u=ux*wx+uy*wy; let v=-ux*wy+uy*wx;
            let su=u*along+0.45*pull+0.12*pull*u*u;
            let sv=v/across;
            out[j*2]=scale*(su*wx-sv*wy)*stretch_x;
            out[j*2+1]=scale*(su*wy+sv*wx)*stretch_y;
        }
        out[96]=out[0]; out[97]=out[1];
    }
    // Invalid arbitrary finite inputs can overflow arithmetic. JNI publishes
    // only successful finite output from its private scratch.
    xy.iter().all(|f| f.is_finite())
}


#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ordinary_and_invalid_projection() {
        let basis = [1.0; SEGMENTS];
        let p = [0.0,1.0,0.0,1.0,1.0,0.0,0.0,0.0,1.0,1.0,1.0];
        let mut out = [42.0;PAIRS*2];
        assert!(project(&basis,&basis,&basis,&p,&mut out));
        assert!(out.iter().all(|&v| v==1.0));
        out.fill(42.0);
        let mut bad=p;
        bad[4]=0.0;
        assert!(!project(&basis,&basis,&basis,&bad,&mut out));
        assert!(out.iter().all(|&v| v==42.0));
        bad=p; bad[0]=f32::NAN;
        assert!(!project(&basis,&basis,&basis,&bad,&mut out));
        assert!(out.iter().all(|&v| v==42.0));
    }
}
