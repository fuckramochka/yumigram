//! Isolated UTF-16 diff masking kernel. Java owns highlighting, original
//! content, visible spans, language, source offsets and rendering.
pub const MAX_UNITS:usize=65_536;
pub fn project(input:&[u16],out:&mut[u16])->Option<()> {
    if input.len()!=out.len() || input.len()>MAX_UNITS{return None;}
    let n=input.len();
    out.copy_from_slice(input);
    let mut start=0;
    while start<n{
        let end=input[start..].iter().position(|&c| c==10).map_or(n,|i|start+i);
        if end>start{
            let c=input[start];
            let meta=match c{
                32|10=>false,
                43|45=>start+3<n && input[start+1]==c && input[start+2]==c && input[start+3]==32,
                _=>true,
            };
            if meta{out[start..end].fill(32);}else{out[start]=32;}
        }
        if end==n{break;}
        start=end+1;
    }
    Some(())
}
#[cfg(test)]mod tests{
    use super::*;
    fn mask(s:&str)->String{
        let v=s.encode_utf16().collect::<Vec<_>>();let mut out=vec![0;v.len()];
        project(&v,&mut out).unwrap();String::from_utf16(&out).unwrap()
    }
    #[test]fn line_semantics(){assert_eq!(mask("diff --git x y\n+foo\r\n-old\n context\n+++ path\n\n"),"              \n foo\r\n old\n context\n        \n\n");}
    #[test]fn preserves_code_units(){
        let v=[43,0xd800,0xdc00,10,0xd800,0xdc00];let mut out=[0;6];
        assert!(project(&v,&mut out).is_some());assert_eq!(out,[32,0xd800,0xdc00,10,32,32]);
    }
}
