//! Bounded parser for the existing Java StaticSvgPath absolute-command subset.
//! UTF-16 code units; no XML, file, network, Android Path or retained state.
const MAX_INPUT: usize = 4096;
const MAX_COMMANDS: usize = 128;
const MAX_OUTPUT: usize = MAX_COMMANDS * 7;

#[inline]
fn is_gap(c: u16) -> bool { matches!(c, 0x20 | 0x09 | 0x0d | 0x0a) }
#[inline]
fn digit(c: u16) -> bool { (b'0' as u16..=b'9' as u16).contains(&c) }
#[inline]
fn arity(c: u16) -> Option<usize> {
    match c { 77 | 76 => Some(2), 72 | 86 => Some(1), 67 => Some(6), 81 => Some(4), 90 => Some(0), _ => None }
}

// Match the greedy Java regex's NUMBER token exactly (ASCII only). If a sixth
// digit follows it, the next iteration sees the illegal adjacent numeric pair.
fn number(input: &[u16], start: usize) -> Option<(usize, f32)> {
    let mut i = start;
    if input.get(i).is_some_and(|&c| c == 43 || c == 45) { i += 1; }
    let int_start = i;
    while i < input.len() && i-int_start < 5 && digit(input[i]) { i += 1; }
    let has_int = i > int_start;
    if input.get(i) == Some(&46) && input.get(i+1).is_some_and(|&c| digit(c)) {
        i += 1;
        let fraction = i;
        while i < input.len() && i-fraction < 5 && digit(input[i]) { i += 1; }
    } else if !has_int { return None; }
    let mut bytes = [0u8; 12];
    for (slot,&unit) in bytes[..i-start].iter_mut().zip(&input[start..i]) { *slot = unit as u8; }
    let f: f32 = std::str::from_utf8(&bytes[..i-start]).ok()?.parse().ok()?;
    if !f.is_finite() || f.abs() > 4096.0 { return None; }
    Some((i,f))
}

/// Flat output `[command, bits32 coordinate..., command,...]`. Returns count
/// only on success. Output is local scratch; partial contents on reject must
/// not be published. Strict Java gap/trailing trim rules are retained.
pub fn parse(input: &[u16], out: &mut [i32]) -> Option<usize> {
    if input.is_empty() || input.len() > MAX_INPUT || out.len() < MAX_OUTPUT { return None; }
    let mut i=0;
    let mut written=0;
    let mut commands=0;
    let mut remaining=0;
    let mut open=false;
    let mut drawn=false;
    let mut previous_number=false;
    while i<input.len() {
        let start_gap=i;
        while i<input.len() && is_gap(input[i]) { i+=1; }
        let comma=input.get(i)==Some(&44);
        if comma { i+=1; while i<input.len() && is_gap(input[i]) { i+=1; } }
        if i==input.len() { if comma { return None; } break; }
        let c=input[i];
        if let Some(n)=arity(c) {
            if comma || remaining!=0 || commands==MAX_COMMANDS || (c!=77 && !open) { return None; }
            out[written]=i32::from(c); written+=1; commands+=1;
            remaining=n; open=c!=90; drawn|=c!=77 && c!=90;
            previous_number=false; i+=1;
        } else if c==43 || c==45 || c==46 || digit(c) {
            if remaining==0 || (comma && !previous_number) || (previous_number && start_gap==i) { return None; }
            let (end,f)=number(input,i)?;
            out[written]=f.to_bits() as i32; written+=1;
            remaining-=1; previous_number=true; i=end;
        } else {
            // Only final String.trim() allows ASCII controls <=0x20. A comma
            // is never permitted at the end, and an unfinished arity rejects.
            if !comma && input[start_gap..].iter().all(|&c| c<=0x20) { break; }
            return None;
        }
    }
    (remaining==0 && drawn).then_some(written)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_svg_path_v1(input:*const u16,input_len:usize,out:*mut i32,out_len:usize)->i32 {
    if input.is_null() || !input.is_aligned() || out.is_null() || !out.is_aligned() || input_len==0
        || input_len>MAX_INPUT || out_len!=MAX_OUTPUT { return -1; }
    let Some(in_end)=(input as usize).checked_add(input_len*2) else { return -1; };
    let Some(out_end)=(out as usize).checked_add(out_len*4) else { return -1; };
    if (input as usize)<out_end && (out as usize)<in_end { return -1; }
    let input=unsafe { std::slice::from_raw_parts(input,input_len) };
    let out=unsafe { std::slice::from_raw_parts_mut(out,out_len) };
    parse(input,out).map_or(-1,|n|n as i32)
}

#[cfg(test)]
mod tests {
    use super::*;
    fn run(s:&str)->Option<Vec<i32>> {
        let units=s.encode_utf16().collect::<Vec<_>>();
        let mut out=[0;MAX_OUTPUT];
        parse(&units,&mut out).map(|n|out[..n].to_vec())
    }
    #[test]
    fn exact_commands_negative_zero_and_group_state() {
        assert_eq!(run("M -0.00000 +0 L.12345,4096.00001 Z M1 2 H-3"),Some(vec![77,
            (-0.0f32).to_bits() as i32,0,76,0.12345f32.to_bits() as i32,4096f32.to_bits() as i32,
            90,77,1f32.to_bits() as i32,2f32.to_bits() as i32,72,(-3f32).to_bits() as i32]));
        assert_eq!(run("M0 0 L1 2\u{0000}\u{000c}\u{001f}"),run("M0 0 L1 2"));
        for invalid in ["M0 0","M0 0 Z","L1 2","M,0 0 L1 2","M0 0 L1-2","M0\u{000c}0 L1 2",
            "M0 0 L1.2.3","M0 0 l1 2","M0 0 L1 2,","M0 0 L4096.00025 2","M0 0 Z L1 2",
            "M0 0 L1 2\u{00a0}","M0 0 L1 2\u{0000}Z","M0 0 L1 2.123456"] {
            assert!(run(invalid).is_none(),"{invalid:?}");
        }
    }
    #[test]
    fn exact_caps_and_bad_c_boundaries() {
        let max=format!("M0 0{}", " C0 0 0 0 0 0".repeat(127));
        assert_eq!(run(&max).unwrap().len(),3+127*7);
        assert!(run(&(max+" L1 2")).is_none());
        let mut path="M0 0L1 2".to_string();path.push_str(&" ".repeat(MAX_INPUT-path.len()));
        assert!(run(&path).is_some());path.push(' ');assert!(run(&path).is_none());
        let input=[77,48,32,48,76,49,32,50];let mut out=[0i32; MAX_OUTPUT];
        assert_eq!(unsafe{yumi_core_svg_path_v1(input.as_ptr(),input.len(),out.as_mut_ptr(),MAX_OUTPUT-1)},-1);
        assert_eq!(unsafe{yumi_core_svg_path_v1(std::ptr::null(),input.len(),out.as_mut_ptr(),MAX_OUTPUT)},-1);
        assert_eq!(unsafe{yumi_core_svg_path_v1(input.as_ptr(),input.len(),out.as_mut_ptr(),MAX_OUTPUT)},6);
        let invalid_surrogate=[77,48,32,48,76,49,32,50,0xd800];
        assert!(parse(&invalid_surrogate,&mut out).is_none());
    }
}
