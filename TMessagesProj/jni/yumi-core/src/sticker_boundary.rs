// One row-major walk with independent vertical column states. Preserve original
// horizontal cross-row predecessor/successor tests and nonzero int semantics.
pub fn scan(pixels:&[i32],w:usize,h:usize,out:&mut[i32])->bool{
    if !(2..=512).contains(&w)||!(2..=512).contains(&h)||pixels.len()!=w*h||out.len()!=2*(w+h){return false;}
    out.fill(-1);
    for y in 0..h{
        let row=y*w;let mut left=-1;let mut right=-1;
        for x in 0..w{
            let i=row+x;let col=h*2+x*2;
            if pixels[i]==0{
                if i>0&&pixels[i-1]!=0{right=x as i32;}
                if left<0&&i+1<pixels.len()&&pixels[i+1]!=0{left=x as i32;}
                if y>0&&pixels[i-w]!=0{out[col+1]=y as i32;}
                if out[col]<0&&y+1<h&&pixels[i+w]!=0{out[col]=y as i32;}
            }else{
                if x==0{left=0;}
                if x==w-1{right=(w-1) as i32;}
                if y==0{out[col]=0;}
                if y==h-1{out[col+1]=(h-1) as i32;}
            }
        }
        out[y*2]=left;out[y*2+1]=right;
    }
    true
}

#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn empty_full_and_unsupported(){
        let mut out=[42;8];
        assert!(!scan(&[0;4],1,4,&mut out));
        assert_eq!(out,[42;8]);
        assert!(scan(&[0;4],2,2,&mut out));
        assert_eq!(out,[-1;8]);
        assert!(scan(&[1;4],2,2,&mut out));
        assert_eq!(out,[0,1,0,1,0,1,0,1]);
    }
}
