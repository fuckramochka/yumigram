//! Source-equivalent UTF-16 range parser candidate for the optional QA Java
//! Emoji.parseEmojis(String, int[]) entry. The ordinary Java owner is retained.
//! Input is code units, including isolated surrogates; output "code" is not
//! necessarily a substring (variation selectors can be omitted by Java).
//! Android spans, drawables, preferences, plugin callbacks, account and data
//! ownership remain untouched.

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Range {
    pub start: usize,
    pub end: usize,
    pub code: Vec<u16>,
}
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Parsed {
    pub ranges: Vec<Range>,
    pub emoji_only: Option<i32>,
}

#[inline]
fn keycap(c: u16) -> bool { (48..=57).contains(&c) || c == 35 || c == 42 }
#[inline]
fn selector(c: u16) -> bool { (0xfe00..=0xfe0f).contains(&c) }
#[inline]
fn modifier(c: u16) -> bool { (0xdffb..=0xdfff).contains(&c) }
#[inline]
fn ordinary(c: u16) -> bool { c != 0xfe0f && c != 10 && c != 32 && c != 9 }

/// A conservative preflight. If no code unit could start an emoji or trigger
/// the Java variation-selector/keycap lookahead, every unit is processed in
/// the plain-text branch. This includes ordinary non-Latin text.
#[inline]
fn possible_emoji_or_selector(c: u16) -> bool {
    matches!(c,0x00a9|0x00ae) || (0x203c..=0x3299).contains(&c)
        || (0xd83c..=0xd83e).contains(&c) || selector(c)
}

/// Shared scanner: output is consumed synchronously; no string or native state
/// outlives this invocation. Allocation failure during code accumulation
/// returns None rather than triggering the aggregate's panic=abort path.
fn scan(
    cs: &[u16],
    initial_only: Option<i32>,
    contains: impl Fn(u16) -> bool,
    mut emit: impl FnMut(usize, usize, &[u16]) -> Option<()>,
) -> Option<Option<i32>> {
    let mut only = initial_only;
    let mut only_active = only.is_some();
    if cs.is_empty() { return Some(only); }
    // Plain text cannot enter an emoji branch or consume a variation
    // selector; preserve Java's unusual caller-supplied counter.
    if cs.iter().all(|&c| !possible_emoji_or_selector(c)) {
        if only_active && cs.iter().any(|&c| ordinary(c)) { only = Some(0); }
        return Some(only);
    }
    let n = cs.len();
    let mut buf: i64 = 0;
    let mut start = None;
    let mut span_len = 0usize;
    let mut previous = 0usize;
    let mut code = Vec::new();
    code.try_reserve_exact(16).ok()?;
    let mut done = false;
    let mut reset = false;
    let mut i = 0usize;
    while i < n {
        let mut c = cs[i];
        let mut not_only = false;
        if (0xd83c..=0xd83e).contains(&c) ||
            (buf != 0 && ((buf as u64) & 0xffffffff00000000) == 0 &&
             (buf & 0xffff) == 0xd83c && (0xdde6..=0xddff).contains(&c)) {
            if start.is_none() { start = Some(i); }
            else if reset { start = Some(i); span_len = 0; reset = false; }
            code.try_reserve(1).ok()?; code.push(c); span_len += 1;
            buf = (buf << 16) | i64::from(c);
        } else if (!code.is_empty() && matches!(c, 0x2640 | 0x2642 | 0x2695))
            || (buf > 0 && (c & 0xf000) == 0xd000) {
            code.try_reserve(1).ok()?; code.push(c); span_len += 1; buf = 0; done = true;
        } else if c == 0x20e3 {
            if i > 0 && keycap(cs[previous]) {
                start = Some(previous); span_len = i - previous + 1;
                code.try_reserve(1).ok()?; code.push(cs[previous]); code.try_reserve(1).ok()?; code.push(c); done = true; reset = false;
            }
        } else if (matches!(c, 0x00a9 | 0x00ae) || (0x203c..=0x3299).contains(&c)) && contains(c) {
            if start.is_none() { start = Some(i); }
            else if reset { start = Some(i); span_len = 0; reset = false; }
            span_len += 1; code.try_reserve(1).ok()?; code.push(c); done = true;
        } else if start.is_some() {
            code.clear(); start = None; span_len = 0; done = false; reset = false;
        } else if ordinary(c) {
            not_only = true;
        }
        if done && i + 2 < n {
            let next = cs[i + 1];
            if next == 0xd83c {
                if modifier(cs[i+2]) {
                    code.try_reserve(2).ok()?; code.extend_from_slice(&cs[i+1..i+3]); span_len += 2; i += 2;
                }
            } else if code.starts_with(&[0xd83c, 0xdff4]) && next == 0xdb40 {
                i += 1;
                loop {
                    if i < n { code.try_reserve(1).ok()?; code.push(cs[i]); }
                    if i+1 < n { code.try_reserve(1).ok()?; code.push(cs[i+1]); }
                    span_len += 2; i += 2;
                    if i >= n || cs[i] != 0xdb40 { i -= 1; break; }
                }
            }
        }
        previous = i;
        let prev_ch = c;
        for a in 0..3 {
            if i + 1 >= n { continue; }
            c = cs[i+1];
            if a == 1 {
                if c == 0x200d && !code.is_empty() {
                    not_only = false; code.try_reserve(1).ok()?; code.push(c);
                    i += 1; span_len += 1; done = false;
                }
            } else if keycap(prev_ch) {
                if selector(c) {
                    start = Some(previous); reset = true;
                    i += 1; span_len += 1;
                    if !done { done = i + 1 >= n; }
                }
            } else if start.is_some() && selector(c) {
                i += 1; span_len += 1;
                if !done { done = i + 1 >= n; }
            }
        }
        if not_only && only_active {
            only = Some(0); only_active = false;
        }
        if done && i + 2 < n && cs[i+1] == 0xd83c && modifier(cs[i+2]) {
            code.try_reserve(2).ok()?; code.extend_from_slice(&cs[i+1..i+3]); span_len += 2; i += 2;
        }
        if done {
            if only_active { only = only.map(|value| value.wrapping_add(1)); }
            if let Some(s) = start {
                if s + span_len <= n { emit(s,s+span_len,&code)?; }
            }
            span_len = 0; start = None; code.clear(); done = false; reset = false;
        }
        i += 1;
    }
    if only_active && !code.is_empty() { only = Some(0); }
    Some(only)
}

/// Standalone host oracle API. Application callers instead use project_wire.
pub fn parse(cs: &[u16], initial_only: Option<i32>, table: &[bool; 65536]) -> Parsed {
    let mut ranges = Vec::new();
    let result = scan(cs, initial_only, |c| table[c as usize], |start,end,code| {
        let mut owned = Vec::new();
        owned.try_reserve_exact(code.len()).ok()?;
        owned.extend_from_slice(code);
        ranges.try_reserve(1).ok()?;
        ranges.push(Range {start,end,code:owned});
        Some(())
    });
    Parsed {ranges,emoji_only:result.expect("host fixture allocation")}
}

pub const WIRE_MAGIC: i32 = 0x454d4a31; // EMJ1
pub const INPUT_MAX: usize = 16_384;
pub const TABLE_MAX: usize = 512;

/// Caller owns output and sizes it for the bounded maximum. Any failure
/// returns None and Java disregards the contents. No Rust-owned allocation
/// crosses JNI. The code membership snapshot is supplied by its Java owner;
/// no persistent native copy or static mutable table.
pub fn project_wire(cs: &[u16], initial_only: Option<i32>, membership: &[u16], out: &mut[i32]) -> Option<usize> {
    if cs.len() > INPUT_MAX || membership.len() > TABLE_MAX ||
        out.len() != 4+5*cs.len() { return None; }
    let mut table = [0u64;1024];
    for &c in membership {
        let i=c as usize;
        table[i/64] |= 1u64 << (i%64);
    }
    let mut p=4usize;
    let mut count=0i32;
    let final_only=scan(cs,initial_only,|c| {
        let i=c as usize;
        table[i/64] & (1u64<<(i%64)) != 0
    },|start,end,code|{
        let next=p.checked_add(3)?.checked_add(code.len())?;
        if next>out.len(){return None;}
        out[p..p+3].copy_from_slice(&[start as i32,end as i32,code.len() as i32]);
        for (dst,&src) in out[p+3..next].iter_mut().zip(code){*dst=i32::from(src);}
        p=next; count+=1; Some(())
    })?;
    out[0]=WIRE_MAGIC;
    out[1]=i32::from(final_only.is_some());
    out[2]=final_only.unwrap_or(0);
    out[3]=count;
    Some(p)
}
