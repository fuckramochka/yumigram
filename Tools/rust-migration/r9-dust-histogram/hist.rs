#[unsafe(no_mangle)]
pub unsafe extern "C" fn dust_histogram(pixels:*const u32,w:usize,h:usize,step:usize,edges:*mut i32)->i32{
    if w==0||h==0||w>1024||h>1024||step==0||step>1024||pixels.is_null()||edges.is_null()
        ||!pixels.is_aligned()||!edges.is_aligned(){return -1;}
    let pixels=unsafe{std::slice::from_raw_parts(pixels,w*h)};
    let edges=unsafe{std::slice::from_raw_parts_mut(edges,8)};
    let mut hist=[0i32;256];let mut count=0i32;
    for y in (0..h).step_by(step){for x in (0..w).step_by(step){
        let c=pixels[y*w+x];if c>>24>24{
            let lum=(((c>>16)&255)*3+((c>>8)&255)*6+(c&255))/10;
            hist[lum as usize]+=1;count+=1;
        }
    }}
    if count==0{return 0;}
    let mut cumulative=hist[0];let mut l=0usize;
    for (i,out) in edges.iter_mut().enumerate(){
        let rank=(count-1).min((i as i32+1)*count/8);
        while cumulative<=rank{l+=1;cumulative+=hist[l];}
        *out=l as i32;
    }
    count
}
