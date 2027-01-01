//! Exact BT.601 integer conversion of a synthetic or locally drawn avatar placeholder.
fn needed(stride:usize,w:usize,h:usize)->Option<usize>{
    if stride<w||h==0{return None;}
    stride.checked_mul(h-1)?.checked_add(w)
}
pub fn convert(px:&[u32],w:usize,h:usize,y:&mut[u8],u:&mut[u8],v:&mut[u8],sy:usize,su:usize,sv:usize)->bool{
    if w==0||h==0||w>1024||h>1024{return false;}
    let cw=(w+1)/2;let ch=(h+1)/2;
    if px.len()!=w*h||
        needed(sy,w,h).is_none_or(|n|n>y.len())||needed(su,cw,ch).is_none_or(|n|n>u.len())||needed(sv,cw,ch).is_none_or(|n|n>v.len()){return false;}
    for row in 0..h{
        let input=&px[row*w..(row+1)*w];
        let out=&mut y[row*sy..row*sy+w];
        for (&c,y) in input.iter().zip(out){
            let r=((c>>16)&255) as i32;let g=((c>>8)&255) as i32;let b=(c&255) as i32;
            *y=(((66*r+129*g+25*b+128)>>8)+16) as u8;
        }
    }
    for row in 0..ch{
        let input=&px[row*2*w..row*2*w+w];
        let us=&mut u[row*su..row*su+cw];let vs=&mut v[row*sv..row*sv+cw];
        for ((&c,u),v) in input.iter().step_by(2).zip(us).zip(vs){
            let r=((c>>16)&255) as i32;let g=((c>>8)&255) as i32;let b=(c&255) as i32;
            *u=(((-38*r-74*g+112*b+128)>>8)+128) as u8;
            *v=(((112*r-94*g-18*b+128)>>8)+128) as u8;
        }
    }
    true
}
