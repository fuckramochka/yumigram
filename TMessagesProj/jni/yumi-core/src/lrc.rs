//! Pure synced-lyrics parser port of `org.telegram.ui.music.LrcParser`.
//! Indices are UTF-16 code units, matching Android `String` APIs. Not wired to JNI.

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Word { pub ms: i64, unclamped_ms: i64, pub text: String, pub start_index: usize, pub end_index: usize }
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Line { pub ms: i64, pub text: String, pub words: Option<Vec<Word>>, repeat_offset_ms: i64 }
impl Line { pub fn word_time_ms(&self, i: usize) -> i64 { self.words.as_ref().and_then(|w| w.get(i)).map(|w| (w.unclamped_ms + self.repeat_offset_ms).max(0)).unwrap_or(0) } }

/// Return the last line whose clamped cue time is at or before `ms`, matching
/// `LrcParser.active`; lines are expected to be in the stable sorted order
/// returned by `parse`.
pub fn active_line_index(lines: &[Line], ms: i64) -> isize {
    let (mut low, mut high) = (0usize, lines.len());
    while low < high {
        let mid = low + (high - low) / 2;
        if lines[mid].ms <= ms { low = mid + 1; } else { high = mid; }
    }
    low as isize - 1
}

/// Return the UTF-16 end index of the last active word, or -1 when no word is
/// active, matching `LrcParser.activeWordEndIndex`.
pub fn active_word_end_index(line: Option<&Line>, ms: i64) -> isize {
    let Some(line) = line else { return -1; };
    let Some(words) = line.words.as_ref().filter(|words| !words.is_empty()) else { return -1; };
    // Java initializes this to zero when timed words exist, so a query before
    // the first word returns 0; only a line with no words returns -1.
    let mut end = 0usize;
    for (index, word) in words.iter().enumerate() {
        if line.word_time_ms(index) <= ms {
            end = word.end_index;
        } else {
            break;
        }
    }
    end as isize
}

fn jtrim(s: &str) -> &str { s.trim_matches(|c: char| (c as u32) <= 0x20) }
fn jsplit_lines(s: &str) -> impl Iterator<Item=&str> { s.split(|c| c=='\r'||c=='\n') }
fn digits(b: &[u8], mut i: usize, min: usize, max: usize) -> Option<(usize, u64)> {
    let start=i; let mut n=0u64; while i<b.len() && b[i].is_ascii_digit() && i-start<max { n=n*10+(b[i]-b'0') as u64; i+=1; }
    if i-start<min { None } else { Some((i,n)) }
}
fn stamp(b:&[u8], i:usize, close:u8)->Option<(usize,i64)> {
    if *b.get(i)? != if close==b']' { b'[' } else { b'<' } { return None; }
    let (j,m)=digits(b,i+1,1,4)?; if *b.get(j)?!=b':' { return None; }
    let (mut k,sec)=digits(b,j+1,2,2)?; if sec>59 { return None; }
    let mut frac=0u64;
    if b.get(k).is_some_and(|x| *x==b'.'||*x==b':') { let start=k+1; let (z,v)=digits(b,start,1,3)?; k=z; let count=k-start; frac=v*10u64.pow((3-count) as u32);
    }
    if *b.get(k)?!=close { return None; }
    Some((k+1,(m as i64)*60000+(sec as i64)*1000+frac as i64))
}
fn all_stamps(s:&str, close:u8)->Vec<(usize,usize,i64)> { let b=s.as_bytes(); let mut out=Vec::new(); let mut i=0; while i<b.len(){ if let Some((e,t))=stamp(b,i,close){out.push((i,e,t));i=e}else{i+=1}} out }
fn utf16_len(s:&str)->usize { s.encode_utf16().count() }
fn utf16_slice(s:&str, start:usize, end:usize)->String {
    // Walk the string once. Recomputing `utf16_len(&s[..i])` for every scalar
    // rescanned every prefix and made cue-heavy lines quadratic in their text
    // length. Keep the same scalar-overlap behavior as the previous helper.
    let mut unit = 0usize;
    let mut out = String::new();
    for c in s.chars() {
        let next = unit + c.len_utf16();
        if next > start && unit < end {
            out.push(c);
        }
        unit = next;
    }
    out
}
fn java_trim_owned(s:&str)->String { jtrim(s).to_owned() }
fn offset(input:&str)->i64 {
    let low=input.to_ascii_lowercase(); let b=low.as_bytes(); let mut i=0;
    while i+8<b.len(){ if b[i..].starts_with(b"[offset:"){ let mut k=i+8; let mut sign=1i64; if k<b.len() && (b[k]==b'+'||b[k]==b'-'){if b[k]==b'-'{sign=-1};k+=1;} if let Some((z,n))=digits(b,k,1,8){if b.get(z)==Some(&b']'){return sign*n as i64;}} } i+=1; } 0
}

pub fn parse(input: Option<&str>) -> Vec<Line> {
    let Some(input)=input else{return Vec::new()}; let shift=offset(input); let mut out=Vec::new();
    for row in jsplit_lines(input) {
        let cues=all_stamps(row,b']'); if cues.is_empty(){continue;}
        let mut raw=String::new(); let mut pos=0; for (a,b,_) in &cues { raw.push_str(&row[pos..*a]);pos=*b; } raw.push_str(&row[pos..]);
        let raw=java_trim_owned(&raw); if raw.is_empty(){continue;}
        let tags=all_stamps(&raw,b'>'); let mut parsed_words:Option<Vec<Word>>=None; let mut clean=raw.clone();
        if !tags.is_empty(){ let mut sb=String::new();let mut last=0;let mut pending:Option<i64>=None;let mut words=Vec::new();
            for (a,b,t) in &tags { if *a>last { let seg=&raw[last..*a];let start=utf16_len(&sb);sb.push_str(seg); if let Some(tm)=pending {if !jtrim(seg).is_empty(){words.push(Word{ms:(tm-shift).max(0),unclamped_ms:tm-shift,text:seg.to_owned(),start_index:start,end_index:utf16_len(&sb)});}} } pending=Some(*t);last=*b; }
            if last<raw.len(){let tail=&raw[last..];let start=utf16_len(&sb);sb.push_str(tail);if let Some(tm)=pending{if !jtrim(tail).is_empty(){words.push(Word{ms:(tm-shift).max(0),unclamped_ms:tm-shift,text:tail.to_owned(),start_index:start,end_index:utf16_len(&sb)});}}}
            let trimmed=java_trim_owned(&sb); if trimmed.is_empty(){continue;} let leading=utf16_len(&sb[..sb.len()-sb.trim_start_matches(|c:char|(c as u32)<=0x20).len()]);
            if leading>0||utf16_len(&trimmed)!=utf16_len(&sb){let mut shifted=Vec::new();for w in words{let s=w.start_index.saturating_sub(leading);let e=w.end_index.saturating_sub(leading).min(utf16_len(&trimmed));if e>s { shifted.push(Word{ms:w.ms,unclamped_ms:w.unclamped_ms,text:utf16_slice(&trimmed,s,e),start_index:s,end_index:e});}}words=shifted;}
            clean=trimmed;if !words.is_empty(){parsed_words=Some(words);}
        }
        let first=cues[0].2;
        for (_,_,t) in cues {if out.len()>=5000{return Vec::new();}out.push(Line{ms:(t-shift).max(0),text:clean.clone(),words:parsed_words.clone(),repeat_offset_ms:t-first});}
    }
    // Java stable sort by clamped line time.
    out.sort_by_key(|l|l.ms);out
}

/// Return the last line whose clamped timestamp is at or before `ms`, or -1
/// when playback is before the first line. Mirrors `LrcParser.active`'s
/// upper-bound binary search over the stable timestamp-sorted result.
pub fn active(lines: &[Line], ms: i64) -> isize {
    let mut low = 0usize;
    let mut high = lines.len();
    while low < high {
        let mid = low + (high - low) / 2;
        if lines[mid].ms <= ms {
            low = mid + 1;
        } else {
            high = mid;
        }
    }
    low as isize - 1
}

#[cfg(test)] mod tests {
 use super::*;
 #[test] fn java_parser_corpus_cases(){
  let v=parse(Some("[01:04.123][00:03.4]repeat\r\n[00:25.07]middle")); assert_eq!(v.iter().map(|x|x.ms).collect::<Vec<_>>(),vec![3400,25070,64123]);
  assert!(parse(Some("[ar:Artist]\n[99:99]x\nplain text\n[01:00]")).is_empty());
  assert_eq!(parse(Some("[offset:+200]\n[00:00.1]a"))[0].ms,0);
  let v=parse(Some("[00:10][01:10]<00:10>Hear <00:10.8>me"));assert_eq!(v[1].word_time_ms(0),70000);assert_eq!(v[1].word_time_ms(1),70800);
  assert_eq!(parse(Some("[00:12]first\n[00:12]second")).iter().map(|l|l.text.as_str()).collect::<Vec<_>>(),vec!["first","second"]);
 }
 #[test] fn utf16_indices_and_fraction_padding(){let v=parse(Some("[00:01.2]<00:01.2>😀x <00:02.34>é"));let w=v[0].words.as_ref().unwrap();assert_eq!(w[0].ms,1200);assert_eq!((w[0].start_index,w[0].end_index),(0,4));assert_eq!(w[1].ms,2340);assert_eq!((w[1].start_index,w[1].end_index),(4,5));}
}
